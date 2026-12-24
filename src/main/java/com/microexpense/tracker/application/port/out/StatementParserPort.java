package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.StatementImportRow;

import java.util.List;

/**
 * Outbound port for parsing raw external bank/wallet statement files (e.g., Yape / BCP / Interbank CSV).
 */
public interface StatementParserPort {

    List<StatementImportRow> parseCsv(String rawCsvContent);
}
