package com.microexpense.tracker.infrastructure.adapter.in.web;

import com.microexpense.tracker.application.dto.UpsertMerchantRuleCommand;
import com.microexpense.tracker.application.port.in.ManageMerchantRulesUseCase;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.MerchantRule;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.MerchantRuleResponse;
import com.microexpense.tracker.infrastructure.adapter.in.web.dto.UpsertMerchantRuleRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rules")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Learned Merchant Rules", description = "Per-user auto-learned categorization rules for merchants and contacts")
public class MerchantRuleController {

    private final ManageMerchantRulesUseCase manageMerchantRulesUseCase;

    public MerchantRuleController(ManageMerchantRulesUseCase manageMerchantRulesUseCase) {
        this.manageMerchantRulesUseCase = manageMerchantRulesUseCase;
    }

    @GetMapping
    @Operation(summary = "List all auto-learned merchant/contact categorization rules for the signed-in user")
    public List<MerchantRuleResponse> listRules(Authentication authentication) {
        return manageMerchantRulesUseCase.listRules(authentication.getName()).stream()
                .map(MerchantRuleResponse::fromDomain)
                .toList();
    }

    @PutMapping
    @Operation(summary = "Create or update an auto-learned categorization rule for a merchant or contact")
    public ResponseEntity<MerchantRuleResponse> upsertRule(
            Authentication authentication,
            @Valid @RequestBody UpsertMerchantRuleRequest request
    ) {
        MerchantRule saved = manageMerchantRulesUseCase.upsertRule(
                authentication.getName(),
                new UpsertMerchantRuleCommand(
                        request.entryKind(),
                        request.merchantName(),
                        request.expenseCategory(),
                        request.expenseNature(),
                        request.incomeCategory()
                )
        );
        return ResponseEntity.ok(MerchantRuleResponse.fromDomain(saved));
    }

    @DeleteMapping("/{entryKind}/{merchantKey}")
    @Operation(summary = "Forget a previously learned categorization rule")
    public ResponseEntity<Void> deleteRule(
            Authentication authentication,
            @PathVariable("entryKind") EntryKind entryKind,
            @PathVariable("merchantKey") String merchantKey
    ) {
        boolean deleted = manageMerchantRulesUseCase.deleteRule(authentication.getName(), entryKind, merchantKey);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
