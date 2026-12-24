package com.microexpense.tracker.domain.service;

import com.microexpense.tracker.domain.model.CurrencyCode;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure domain parser extracting structured cashflow transactions from Peruvian mobile push notifications
 * (Yape, Plin, BCP, Interbank, BBVA, Scotiabank) while safely ignoring promotions, ads, and OTP alerts.
 */
public class MobileNotificationParser {

    private static final List<String> OUTFLOW_KEYWORDS = List.of(
            "yapeaste", "plineaste", "enviaste un plin", "enviaste s/", "consumiste",
            "realizaste una compra", "compra aprobada", "compra por", "pago exitoso", "pagaste"
    );

    private static final List<String> INFLOW_KEYWORDS = List.of(
            "te yapearon", "te plinearon", "te envio un pago", "recibiste un plin",
            "recibiste una transferencia", "recibiste s/", "recibiste usd", "recibiste us$",
            "abono en cuenta", "deposito recibido"
    );

    private static final List<String> NOISE_KEYWORDS = List.of(
            "gana ", "sorteo", "promocion", "descuento", "dscto", "clave dinamica",
            "codigo de verificacion", "token digital", "cupon", "cashback"
    );

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?i)(s/|pen|us\\$|usd|\\$)\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"
    );

    private static final Pattern COUNTERPARTY_PATTERN = Pattern.compile(
            "(?i)(?:\\b(?:a|en|de)\\s+)([\\p{L}0-9\\*\\.&'\\-\\s]{2,60}?)(?:\\s+(?:por yape|por plin|con tu tarjeta|el \\d{2}/\\d{2})|[.!\\n]|$)"
    );

    public record ParsedNotification(
            boolean isIncome,
            BigDecimal amount,
            CurrencyCode currency,
            String merchantOrCounterparty
    ) {
    }

    public Optional<ParsedNotification> parse(String title, String body) {
        String combinedRaw = combine(title, body);
        if (combinedRaw.isEmpty()) {
            return Optional.empty();
        }

        String normalized = normalizeAsciiLower(combinedRaw);
        if (containsAny(normalized, NOISE_KEYWORDS)) {
            return Optional.empty();
        }

        boolean isInflow = containsAny(normalized, INFLOW_KEYWORDS);
        boolean isOutflow = containsAny(normalized, OUTFLOW_KEYWORDS);
        if (isInflow == isOutflow) {
            // Neither recognized transactional verb nor unambiguous direction -> ignore safely
            return Optional.empty();
        }

        Matcher amountMatcher = AMOUNT_PATTERN.matcher(combinedRaw);
        if (!amountMatcher.find()) {
            return Optional.empty();
        }

        String currencyToken = amountMatcher.group(1).toUpperCase(Locale.ROOT);
        CurrencyCode currency = (currencyToken.contains("US") || currencyToken.equals("$"))
                ? CurrencyCode.USD
                : CurrencyCode.PEN;

        BigDecimal amount = new BigDecimal(amountMatcher.group(2).replace(",", ""));
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return Optional.empty();
        }

        String merchant = extractCounterparty(combinedRaw, amountMatcher.end(), isInflow);
        return Optional.of(new ParsedNotification(isInflow, amount, currency, merchant));
    }

    private String extractCounterparty(String rawText, int afterAmountIndex, boolean isInflow) {
        String tail = rawText.substring(Math.min(afterAmountIndex, rawText.length()));
        Matcher tailMatcher = COUNTERPARTY_PATTERN.matcher(tail);
        if (tailMatcher.find()) {
            String candidate = tailMatcher.group(1).trim();
            if (!candidate.isEmpty()) {
                return truncate(candidate, 120);
            }
        }

        // Pattern like "Carlos Diaz te envió un pago por S/ 45.00"
        String prefix = rawText.substring(0, Math.min(afterAmountIndex, rawText.length()));
        String normalizedPrefix = normalizeAsciiLower(prefix);
        int teEnvioIdx = normalizedPrefix.indexOf("te envio");
        if (isInflow && teEnvioIdx > 0) {
            String sender = prefix.substring(0, teEnvioIdx)
                    .replaceFirst("(?i)^.*?(?:yape!?|plin!?)\\s*[:\\-]?\\s*", "")
                    .trim();
            if (sender.length() >= 2) {
                return truncate(sender, 120);
            }
        }

        return isInflow ? "Mobile Transfer Inflow" : "Mobile Notification Payment";
    }

    private String combine(String title, String body) {
        String t = title == null ? "" : title.trim();
        String b = body == null ? "" : body.trim();
        if (t.isEmpty()) return b;
        if (b.isEmpty()) return t;
        return t + " " + b;
    }

    private String normalizeAsciiLower(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private boolean containsAny(String haystack, List<String> keywords) {
        for (String keyword : keywords) {
            if (haystack.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String truncate(String value, int maxLen) {
        return value.length() <= maxLen ? value : value.substring(0, maxLen).trim();
    }
}
