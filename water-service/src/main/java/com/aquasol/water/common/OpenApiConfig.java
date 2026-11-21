package com.aquasol.water.common;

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
    public OpenAPI waterServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AquaSol - Water Service API")
                        .version("0.1.0")
                        .description("Niveau du reservoir, eau disponible, consommation et historique. "
                                + "Lecture seule pour AGRICULTEUR et ADMIN. Donnees simulees recues par RabbitMQ."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
