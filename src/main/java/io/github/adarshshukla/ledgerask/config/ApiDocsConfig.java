package io.github.adarshshukla.ledgerask.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ApiDocsConfig {

    @Bean
    OpenAPI apiDocs() {
        return new OpenAPI().info(new Info().title("LedgerAsk API").version("1.0")
                .description("Every endpoint needs a login and returns only that customer's data."));
    }
}
