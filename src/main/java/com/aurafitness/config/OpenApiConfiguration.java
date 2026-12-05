package com.aurafitness.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springdoc.core.customizers.OpenApiCustomizer;

import java.util.List;

@Configuration
public class OpenApiConfiguration {
    @Bean OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("AURA Fitness API").version("v1"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .schemaRequirement("bearerAuth",new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"));
    }
    @Bean OpenApiCustomizer publicOperations() {
        return api -> {
            for (String path : List.of("/api/v1/auth/signup", "/api/v1/auth/verify-email", "/api/v1/auth/account-login", "/api/v1/auth/login", "/api/v1/organizations")) {
                var item = api.getPaths().get(path);
                if (item != null && item.getPost() != null) item.getPost().setSecurity(List.of());
            }
        };
    }
}
