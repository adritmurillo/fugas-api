package com.microexpense.tracker.infrastructure.adapter.out.importer;

import com.microexpense.tracker.application.dto.StatementImportRow;
import com.microexpense.tracker.application.port.out.StatementParserPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvCodec;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Outbound adapter parsing bank and wallet (Yape / Plin / BCP / Interbank) CSV exports into
 * normalized {@link StatementImportRow} records using strict all-or-nothing validation.
 */
public class CsvStatementParserAdapter implements StatementParserPort {

    private static final List<DateTimeFormatter> SUPPORTED_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy")
    );

    private static final Set<String> INCOME_TYPE_TOKENS = Set.of(
            "income", "inflow", "abono", "ingreso", "te yapearon", "te plinearon", "deposito", "credit", "cr"
    );
    private static final Set<String> EXPENSE_TYPE_TOKENS = Set.of(
            "expense", "outflow", "pago", "yapeo", "yapeaste", "plineaste", "cargo", "salida", "debit", "dr", "consumo"
    );

    @Override
    public List<StatementImportRow> parseCsv(String rawCsvContent) {
        List<List<String>> rows = CsvCodec.parseRecords(rawCsvContent);
        if (rows.size() <= 1) {
            return List.of();
        }

        ColumnMapping mapping = resolveHeaders(rows.get(0));
        List<StatementImportRow> parsed = new ArrayList<>(rows.size() - 1);
        List<String> errors = new ArrayList<>();

        for (int i = 1; i < rows.size(); i++) {
            int rowNumber = i + 1;
            List<String> row = rows.get(i);
            try {
                parsed.add(parseRow(row, rowNumber, mapping));
            } catch (RuntimeException e) {
                errors.add("Row " + rowNumber + ": " + e.getMessage());
            }
        }

        if (!errors.isEmpty()) {
            throw new DomainValidationException(
                    "Statement CSV validation failed (no transactions imported): " + String.join(" | ", errors)
            );
        }
        return List.copyOf(parsed);
    }

    private ColumnMapping resolveHeaders(List<String> headerRow) {
        Map<String, Integer> indexByName = new HashMap<>();
        for (int i = 0; i < headerRow.size(); i++) {
            indexByName.put(normalizeHeader(headerRow.get(i)), i);
        }

        int dateCol = findRequiredColumn(indexByName, List.of("date", "fecha", "fecha_operacion"), "date/fecha");
        int amountCol = findRequiredColumn(indexByName, List.of("amount", "monto", "importe"), "amount/monto");
        int descCol = findRequiredColumn(indexByName,
                List.of("description", "descripcion", "detalle", "origen_destino", "concepto", "comercio"),
                "description/descripcion");

        Integer typeCol = findOptionalColumn(indexByName, List.of("type", "tipo", "tipo_transaccion", "movimiento"));
        Integer currencyCol = findOptionalColumn(indexByName, List.of("currency", "moneda"));
        Integer rateCol = findOptionalColumn(indexByName, List.of("exchange_rate", "exchange_rate_to_pen", "tipo_cambio"));
        Integer opIdCol = findOptionalColumn(indexByName, List.of("operation_id", "nro_operacion", "codigo_operacion", "operacion"));

        return new ColumnMapping(dateCol, typeCol, amountCol, currencyCol, rateCol, descCol, opIdCol);
    }

    private StatementImportRow parseRow(List<String> row, int rowNumber, ColumnMapping map) {
        LocalDate date = parseDate(readCell(row, map.dateCol));
        BigDecimal signedAmount = parseAmount(readCell(row, map.amountCol));
        if (signedAmount.compareTo(BigDecimal.ZERO) == 0) {
            throw new DomainValidationException("Amount cannot be zero.");
        }

        boolean isIncome = resolveDirection(row, map.typeCol, signedAmount);
        BigDecimal positiveAmount = signedAmount.abs();

        String rawCurrency = map.currencyCol == null ? "" : readCell(row, map.currencyCol);
        CurrencyCode currency = rawCurrency.isEmpty()
                ? CurrencyCode.PEN
                : CurrencyCode.fromStorageValue(rawCurrency);

        String rawRate = map.rateCol == null ? "" : readCell(row, map.rateCol);
        BigDecimal exchangeRate = rawRate.isEmpty()
                ? (currency == CurrencyCode.PEN ? BigDecimal.ONE : null)
                : new BigDecimal(rawRate);

        String description = readCell(row, map.descCol);
        if (description.length() > 120) {
            description = description.substring(0, 120);
        }
        String operationId = map.opIdCol == null ? "" : readCell(row, map.opIdCol);

        return new StatementImportRow(
                rowNumber,
                date,
                isIncome,
                positiveAmount,
                currency,
                exchangeRate,
                description,
                operationId
        );
    }

    private boolean resolveDirection(List<String> row, Integer typeCol, BigDecimal signedAmount) {
        if (typeCol != null) {
            String rawType = normalizeHeader(readCell(row, typeCol)).replace("_", " ");
            if (!rawType.isEmpty()) {
                if (INCOME_TYPE_TOKENS.contains(rawType)) {
                    return true;
                }
                if (EXPENSE_TYPE_TOKENS.contains(rawType)) {
                    return false;
                }
                throw new DomainValidationException("Unrecognized transaction type: '" + readCell(row, typeCol) + "'.");
            }
        }
        // Fallback: signed amounts (negative = expense, positive = income)
        return signedAmount.compareTo(BigDecimal.ZERO) > 0;
    }

    private LocalDate parseDate(String rawDate) {
        if (rawDate.isEmpty()) {
            throw new DomainValidationException("Date is blank.");
        }
        // Strip optional timestamp part (e.g., "15/12/2026 14:30:00" -> "15/12/2026")
        String datePart = rawDate.split("\\s+")[0];
        for (DateTimeFormatter formatter : SUPPORTED_DATE_FORMATS) {
            try {
                return LocalDate.parse(datePart, formatter);
            } catch (DateTimeParseException ignored) {
                // Try next supported date pattern
            }
        }
        throw new DomainValidationException("Unsupported date format: '" + rawDate + "'.");
    }

    private BigDecimal parseAmount(String rawAmount) {
        if (rawAmount.isEmpty()) {
            throw new DomainValidationException("Amount is blank.");
        }
        String cleaned = rawAmount
                .replace("S/", "")
                .replace("s/", "")
                .replace("$", "")
                .replace("PEN", "")
                .replace("USD", "")
                .replace(",", "")
                .trim();
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new DomainValidationException("Invalid numeric amount: '" + rawAmount + "'.");
        }
    }

    private String readCell(List<String> row, int colIndex) {
        if (colIndex >= row.size()) {
            return "";
        }
        return row.get(colIndex).trim();
    }

    private int findRequiredColumn(Map<String, Integer> headers, List<String> aliases, String label) {
        Integer found = findOptionalColumn(headers, aliases);
        if (found == null) {
            throw new DomainValidationException("Missing required CSV column: " + label + ".");
        }
        return found;
    }

    private Integer findOptionalColumn(Map<String, Integer> headers, List<String> aliases) {
        for (String alias : aliases) {
            Integer idx = headers.get(alias);
            if (idx != null) {
                return idx;
            }
        }
        return null;
    }

    private String normalizeHeader(String raw) {
        String decomposed = Normalizer.normalize(raw == null ? "" : raw, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("[\\s-]+", "_");
    }

    private record ColumnMapping(
            int dateCol,
            Integer typeCol,
            int amountCol,
            Integer currencyCol,
            Integer rateCol,
            int descCol,
            Integer opIdCol
    ) {
    }
}
