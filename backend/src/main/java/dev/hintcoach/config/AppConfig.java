package dev.hintcoach.config;

import java.time.Clock;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

	/** One UTC clock for the whole app. Tests replace it to move time forward. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	/** Adds the "Authorize" button to Swagger UI, so you can paste a JWT there. */
	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info()
						.title("HintCoach API")
						.version("v1")
						.description("LeetCode hints that teach, not solve."))
				.components(new Components().addSecuritySchemes("jwt",
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				.addSecurityItem(new SecurityRequirement().addList("jwt"));
	}
}
