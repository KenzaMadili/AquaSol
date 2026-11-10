package com.aquasol.farm.common;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI farmServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AquaSol - Farm Service API")
                        .version("0.1.0")
                        .description("Gestion des exploitations (CRUD). Reserve au role AGRICULTEUR, "
                                + "chaque utilisateur ne voit que ses propres exploitations."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
