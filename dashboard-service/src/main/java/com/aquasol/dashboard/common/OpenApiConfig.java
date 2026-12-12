package com.aquasol.dashboard.common;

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
    public OpenAPI dashboardServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AquaSol - Dashboard API")
                        .version("0.1.0")
                        .description("Synthese de l exploitation de l agriculteur (eau, solaire, meteo, irrigation, alertes) "
                                + "en un seul appel. Chaque section indique si sa donnee est disponible, ancienne ou absente."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
