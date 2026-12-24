package com.microexpense.tracker.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI trackerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Micro-Expense (\"Small Leaks\") & Personal Finance API")
                        .version("2.0.0")
                        .description("Hexagonal REST API for personal cashflow, discretionary budget pacing, "
                                + "multi-currency (PEN/USD) tracking, savings goals, idempotent Yape/bank CSV imports, "
                                + "recurring subscription detection, and Excel-safe report exports."));
    }
}
