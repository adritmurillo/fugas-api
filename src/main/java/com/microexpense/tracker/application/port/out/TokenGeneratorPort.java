package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.AuthToken;
import com.microexpense.tracker.domain.model.UserAccount;

/**
 * Outbound port abstracting signed JWT access token issuance.
 */
public interface TokenGeneratorPort {

    AuthToken issueAccessToken(UserAccount user);
}
