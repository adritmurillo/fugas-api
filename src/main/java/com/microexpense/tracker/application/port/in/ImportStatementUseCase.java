package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.StatementImportResult;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;

public interface ImportStatementUseCase {

    StatementImportResult importCsvStatement(String userId, String rawCsvContent, TransactionSource source);

    default StatementImportResult importCsvStatement(String rawCsvContent, TransactionSource source) {
        return importCsvStatement(UserAccount.DEFAULT_LOCAL_USER_ID, rawCsvContent, source);
    }
}
