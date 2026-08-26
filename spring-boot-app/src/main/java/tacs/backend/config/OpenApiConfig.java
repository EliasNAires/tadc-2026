package tacs.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
@Profile("dev")
public class OpenApiConfig {

	@Bean
	OpenAPI planCastOpenApi() {
		final String scheme = "bearerAuth";
		return new OpenAPI()
			.info(new Info()
				.title("PlanCast API")
				.version("1.0")
				.description("API REST PlanCast — TP TACS 2026-C2"))
			.addSecurityItem(new SecurityRequirement().addList(scheme))
			.components(new Components().addSecuritySchemes(scheme,
				new SecurityScheme()
					.name(scheme)
					.type(SecurityScheme.Type.HTTP)
					.scheme("bearer")
					.bearerFormat("JWT")));
	}
}
