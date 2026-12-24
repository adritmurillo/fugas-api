package com.microexpense.tracker.infrastructure.config;

import com.microexpense.tracker.application.port.out.PasswordHasherPort;
import com.microexpense.tracker.application.port.out.TokenGeneratorPort;
import com.microexpense.tracker.infrastructure.adapter.out.security.BCryptPasswordHasherAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.security.JwtTokenGeneratorAdapter;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

@Configuration
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class SecurityConfiguration {

    private static final int MIN_SECRET_BYTES = 32;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/api/v1/auth/register",
                                "/api/v1/auth/login"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public PasswordHasherPort passwordHasherPort(PasswordEncoder passwordEncoder) {
        return new BCryptPasswordHasherAdapter(passwordEncoder);
    }

    @Bean
    public JwtDecoder jwtDecoder(@Value("${tracker.security.jwt-secret}") String secret) {
        SecretKey key = buildHmacKey(secret);
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public JwtEncoder jwtEncoder(@Value("${tracker.security.jwt-secret}") String secret) {
        SecretKey key = buildHmacKey(secret);
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    public TokenGeneratorPort tokenGeneratorPort(
            JwtEncoder jwtEncoder,
            Clock clock,
            @Value("${tracker.security.jwt-expiration-seconds:86400}") long expirationSeconds
    ) {
        return new JwtTokenGeneratorAdapter(jwtEncoder, clock, expirationSeconds);
    }

    private SecretKey buildHmacKey(String secret) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "tracker.security.jwt-secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256."
            );
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }
}
