package tacs.backend.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
	"springdoc.api-docs.enabled=false",
	"springdoc.swagger-ui.enabled=false",
	"plancast.persistence=memory",
	// El perfil prod no trae default para el secreto (ADR-040); el test lo provee.
	"plancast.jwt.secret=test-secret-not-for-prod-0123456789abcdef"
})
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class OpenApiProdHiddenTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void swagger_prodHidden() throws Exception {
		mockMvc.perform(get("/man/swagger")).andExpect(status().isNotFound());
	}
}
