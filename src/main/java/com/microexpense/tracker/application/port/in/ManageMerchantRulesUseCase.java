package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.UpsertMerchantRuleCommand;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.MerchantRule;

import java.util.List;

/**
 * Inbound port for per-user learned merchant auto-categorization rules.
 */
public interface ManageMerchantRulesUseCase {

    List<MerchantRule> listRules(String userId);

    MerchantRule upsertRule(String userId, UpsertMerchantRuleCommand command);

    boolean deleteRule(String userId, EntryKind entryKind, String merchantKey);
}
