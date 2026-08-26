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
	"plancast.persistence=memory"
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
