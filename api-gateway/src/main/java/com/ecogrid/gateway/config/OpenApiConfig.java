package com.ecogrid.gateway.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3.0 configuration for EcoGrid API Gateway.
 *
 * Configures the unified Swagger UI dashboard with Bearer JWT authorizer across all routed microservices.
 */
@Configuration
public class OpenApiConfig {

    public static final String SECURITY_SCHEME_NAME = "Bearer Authentication";

    @Bean
    public OpenAPI gatewayOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("EcoGrid API Gateway — Unified Platform Documentation")
                        .version("1.0.0")
                        .description("Decentralized Renewable Energy P2P Trading Platform — Unified API Gateway Documentation. " +
                                "Authenticate via /api/auth/login and click 'Authorize' to test protected endpoints across all services.")
                        .contact(new Contact().name("EcoGrid Architecture Team").email("team@ecogrid.internal"))
                        .license(new License().name("Apache 2.0").url("https://www.apache.org/licenses/LICENSE-2.0")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT Bearer token authorizer. Enter the token obtained from /api/auth/login. " +
                                        "Swagger UI automatically prepends 'Bearer '.")));
    }
}

