package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Package-private RFC 4180 CSV encoder/parser and atomic file writer.
 */
public final class CsvCodec {

    private CsvCodec() {
    }

    public static void ensureFileInitialized(Path filePath, String headerLine) {
        try {
            Path parent = filePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (Files.notExists(filePath) || Files.size(filePath) == 0L) {
                writeAtomically(filePath, headerLine + System.lineSeparator());
            }
        } catch (IOException e) {
            throw new StorageException("Failed to initialize storage file: " + filePath, e);
        }
    }

    public static void writeAtomically(Path targetFile, String content) {
        Path parent = targetFile.toAbsolutePath().getParent();
        Path tempFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            tempFile = Files.createTempFile(parent, ".tmp-", ".csv");
            Files.writeString(tempFile, content, StandardCharsets.UTF_8);

            try {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            cleanupTempFileQuietly(tempFile);
            throw new StorageException("Failed to write storage file: " + targetFile, e);
        }
    }

    public static String formatRow(List<String> fields) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(escapeField(fields.get(i)));
        }
        return builder.toString();
    }

    public static List<List<String>> parseRecords(String csvContent) {
        List<List<String>> records = new ArrayList<>();
        if (csvContent == null || csvContent.isEmpty()) {
            return records;
        }

        int startIndex = (csvContent.charAt(0) == '\uFEFF') ? 1 : 0;

        List<String> currentRow = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldStartedWithQuote = false;
        boolean justClosedQuote = false;

        for (int i = startIndex; i < csvContent.length(); i++) {
            char ch = csvContent.charAt(i);

            if (inQuotes) {
                if (ch == '"') {
                    boolean nextIsQuote = (i + 1 < csvContent.length() && csvContent.charAt(i + 1) == '"');
                    if (nextIsQuote) {
                        currentField.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                        justClosedQuote = true;
                    }
                } else {
                    currentField.append(ch);
                }
                continue;
            }

            if (justClosedQuote) {
                if (ch == ',') {
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                    fieldStartedWithQuote = false;
                    justClosedQuote = false;
                } else if (ch == '\n' || ch == '\r') {
                    if (ch == '\r' && i + 1 < csvContent.length() && csvContent.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(currentField.toString());
                    records.add(currentRow);
                    currentRow = new ArrayList<>();
                    currentField.setLength(0);
                    fieldStartedWithQuote = false;
                    justClosedQuote = false;
                } else {
                    throw new StorageException("Malformed CSV: unexpected character '" + ch + "' after closing quote.");
                }
                continue;
            }

            if (ch == '"' && currentField.isEmpty() && !fieldStartedWithQuote) {
                inQuotes = true;
                fieldStartedWithQuote = true;
            } else if (ch == ',') {
                currentRow.add(currentField.toString());
                currentField.setLength(0);
                fieldStartedWithQuote = false;
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < csvContent.length() && csvContent.charAt(i + 1) == '\n') {
                    i++;
                }
                if (!currentRow.isEmpty() || !currentField.isEmpty()) {
                    currentRow.add(currentField.toString());
                    records.add(currentRow);
                    currentRow = new ArrayList<>();
                    currentField.setLength(0);
                    fieldStartedWithQuote = false;
                }
            } else {
                currentField.append(ch);
            }
        }

        if (inQuotes) {
            throw new StorageException("Malformed CSV: unclosed quoted field at end of file.");
        }

        if (!currentRow.isEmpty() || !currentField.isEmpty() || justClosedQuote) {
            currentRow.add(currentField.toString());
            records.add(currentRow);
        }

        return records;
    }

    private static String escapeField(String raw) {
        String value = (raw == null) ? "" : raw;
        boolean needsQuotes = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;

        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static void cleanupTempFileQuietly(Path tempFile) {
        if (tempFile == null) {
            return;
        }
        try {
            Files.deleteIfExists(tempFile);
        } catch (IOException ignored) {
            // Preserve the root StorageException.
        }
    }
}
