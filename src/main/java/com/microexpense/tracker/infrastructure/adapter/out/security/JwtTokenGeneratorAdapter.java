package com.microexpense.tracker.infrastructure.adapter.out.security;

import com.microexpense.tracker.application.dto.AuthToken;
import com.microexpense.tracker.application.port.out.TokenGeneratorPort;
import com.microexpense.tracker.domain.model.UserAccount;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Outbound security adapter issuing HS256 signed JWT access tokens with user ID as subject ({@code sub}).
 */
public class JwtTokenGeneratorAdapter implements TokenGeneratorPort {

    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final long expirationSeconds;

    public JwtTokenGeneratorAdapter(JwtEncoder jwtEncoder, Clock clock, long expirationSeconds) {
        this.jwtEncoder = Objects.requireNonNull(jwtEncoder, "JwtEncoder must not be null.");
        this.clock = Objects.requireNonNull(clock, "Clock must not be null.");
        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException("JWT expiration seconds must be positive.");
        }
        this.expirationSeconds = expirationSeconds;
    }

    @Override
    public AuthToken issueAccessToken(UserAccount user) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(expirationSeconds);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("micro-expense-tracker")
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(user.id())
                .claim("email", user.email())
                .claim("name", user.fullName())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String tokenValue = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthToken(tokenValue, "Bearer", expirationSeconds);
    }
}
