package com.microexpense.tracker.domain.service;

import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Pure domain classifier mapping Peruvian/Latam merchant descriptions to categories and expense natures.
 */
public final class TransactionClassifier {

    private static final BigDecimal MICRO_EXPENSE_THRESHOLD_PEN = new BigDecimal("35.00");

    private static final List<String> BILL_AND_SUBSCRIPTION_KEYWORDS = List.of(
            "netflix", "spotify", "icloud", "apple.com", "google one", "youtube", "disney",
            "hbo", "max", "prime video", "chatgpt", "openai", "claude", "github", "aws",
            "alquiler", "renta", "luz del sur", "enel", "pluz", "sedapal", "calidda",
            "claro", "movistar", "entel", "bitel", "win internet", "gimnasio", "smartfit", "seguro"
    );

    private static final List<String> FOOD_KEYWORDS = List.of(
            "tambo", "oxxo", "mass", "listo", "starbucks", "cafe", "cafeteria", "panaderia",
            "rappi", "pedidosya", "bembos", "kfc", "mcdonald", "popeyes", "polleria", "chifa",
            "restaurante", "bodega", "plaza vea", "metro", "wong", "tottus", "vivanda", "snack", "menu"
    );

    private static final List<String> TRANSPORT_KEYWORDS = List.of(
            "uber", "indrive", "cabify", "didi", "yango", "taxi", "metropolitano", "corredor",
            "linea 1", "tren", "peaje", "grifo", "primax", "repsol", "petroperu", "estacionamiento", "pasaje"
    );

    private static final List<String> ONLINE_SHOPPING_KEYWORDS = List.of(
            "amazon", "mercadolibre", "mercado libre", "temu", "aliexpress", "shein",
            "falabella", "ripley", "oechsle", "promart", "sodimac", "steam", "playstation"
    );

    private static final List<String> SALARY_KEYWORDS = List.of("sueldo", "planilla", "haberes", "nomina", "payroll", "salary");
    private static final List<String> BUSINESS_KEYWORDS = List.of("venta", "ventas", "pos", "izipay", "niubiz", "culqi", "tienda", "minimarket", "caja");
    private static final List<String> FREELANCE_KEYWORDS = List.of("honorarios", "freelance", "consultoria", "servicio", "factura", "proyecto", "client");
    private static final List<String> BONUS_KEYWORDS = List.of("bono", "gratificacion", "cts", "utilidades", "comision", "reembolso", "devolucion");

    public ExpenseCategory classifyExpenseCategory(String description) {
        String normalized = normalize(description);
        if (containsAny(normalized, BILL_AND_SUBSCRIPTION_KEYWORDS)) {
            return ExpenseCategory.BILLS_SERVICES;
        }
        if (containsAny(normalized, FOOD_KEYWORDS)) {
            return ExpenseCategory.FOOD_SNACKS;
        }
        if (containsAny(normalized, TRANSPORT_KEYWORDS)) {
            return ExpenseCategory.TRANSPORT;
        }
        if (containsAny(normalized, ONLINE_SHOPPING_KEYWORDS)) {
            return ExpenseCategory.ONLINE_SHOPPING;
        }
        return ExpenseCategory.OTHER;
    }

    public ExpenseNature classifyExpenseNature(String description, BigDecimal amountPen, ExpenseCategory category) {
        String normalized = normalize(description);
        if (category == ExpenseCategory.BILLS_SERVICES || containsAny(normalized, BILL_AND_SUBSCRIPTION_KEYWORDS)) {
            return ExpenseNature.FIXED;
        }
        if (amountPen != null && amountPen.compareTo(MICRO_EXPENSE_THRESHOLD_PEN) <= 0) {
            return ExpenseNature.MICRO;
        }
        return ExpenseNature.REGULAR;
    }

    public IncomeCategory classifyIncomeCategory(String description) {
        String normalized = normalize(description);
        if (containsAny(normalized, SALARY_KEYWORDS)) {
            return IncomeCategory.SALARY;
        }
        if (containsAny(normalized, BUSINESS_KEYWORDS)) {
            return IncomeCategory.BUSINESS_SALES;
        }
        if (containsAny(normalized, FREELANCE_KEYWORDS)) {
            return IncomeCategory.FREELANCE;
        }
        if (containsAny(normalized, BONUS_KEYWORDS)) {
            return IncomeCategory.BONUS_EXTRA;
        }
        return IncomeCategory.OTHER;
    }

    public static String normalizeMerchantKey(String rawDescription) {
        if (rawDescription == null) {
            return "";
        }
        String ascii = normalize(rawDescription);
        // Remove trailing operation codes, card masks, and standalone numeric tokens
        String cleaned = ascii
                .replaceAll("\\*[0-9a-z]+", " ")
                .replaceAll("#[0-9a-z]+", " ")
                .replaceAll("\\b\\d+\\b", " ")
                .replaceAll("[^a-z\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned;
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    private static boolean containsAny(String haystack, List<String> keywords) {
        if (haystack.isEmpty()) {
            return false;
        }
        for (String keyword : keywords) {
            if (haystack.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
