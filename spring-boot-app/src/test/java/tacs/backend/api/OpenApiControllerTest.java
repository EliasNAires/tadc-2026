package tacs.backend.api;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class OpenApiControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void swaggerUi_dev() throws Exception {
		mockMvc.perform(get("/man/swagger"))
			.andExpect(status().is3xxRedirection());
	}

	@Test
	void apiDocs_generated() throws Exception {
		mockMvc.perform(get("/man/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.openapi").exists())
			.andExpect(jsonPath("$.paths['/api/auth/signup']").exists())
			.andExpect(jsonPath("$.paths['/api/auth/login']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/statistics']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users'].get.responses['401']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users'].get.responses['403']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users/{id}/role']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users/{id}/role'].patch.responses['401']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users/{id}/role'].patch.responses['403']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users/{id}/role'].patch.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/users/{id}/role'].patch.responses['409']").exists())
			.andExpect(jsonPath("$.components.schemas.AssignUserRoleRequest").exists())
			.andExpect(jsonPath("$.paths['/api/admin/statistics'].get.responses['401']").exists())
			.andExpect(jsonPath("$.paths['/api/admin/statistics'].get.responses['403']").exists())
			.andExpect(jsonPath("$.components.schemas.AdminStatisticsResponse").exists())
			.andExpect(jsonPath("$.paths['/api/telegram/webhook']").exists())
			.andExpect(jsonPath("$.paths['/api/telegram/webhook'].post.responses['400']").exists())
			.andExpect(jsonPath("$.paths['/api/telegram/webhook'].post.responses['401']").exists())
			.andExpect(jsonPath("$.components.schemas.SignupRequest.properties.role").doesNotExist());
	}

	@Test
	void apiDocs_declaraSchemaApiError() throws Exception {
		mockMvc.perform(get("/man/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.components.schemas.ApiError").exists())
			.andExpect(jsonPath("$.components.schemas.ApiError.properties.code").exists())
			.andExpect(jsonPath("$.components.schemas.ApiError.properties.message").exists());
	}

	@Test
	void apiDocs_erroresUsanApiError() throws Exception {
		mockMvc.perform(get("/man/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401'].content['application/json'].schema['$ref']").value(endsWith("/ApiError")))
			.andExpect(jsonPath("$.paths['/api/activities'].post.responses['403'].content['application/json'].schema['$ref']").value(endsWith("/ApiError")));
	}

	@Test
	void apiDocs_declaraSummaryYRequisitoDeJwt() throws Exception {
		mockMvc.perform(get("/man/api-docs"))
			.andExpect(status().isOk())
			// summary presente en endpoints publicos y protegidos
			.andExpect(jsonPath("$.paths['/api/auth/login'].post.summary").isNotEmpty())
			.andExpect(jsonPath("$.paths['/api/activities'].post.summary").isNotEmpty())
			// login es publico: security vacia anula el requisito global de bearerAuth
			.andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
			// crear actividad exige JWT
			.andExpect(jsonPath("$.paths['/api/activities'].post.security[0].bearerAuth").exists());
	}
}
