package tacs.backend.api.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TelegramWebhookDisabledTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void webhookDisabled_returns404() throws Exception {
		mockMvc.perform(post("/api/telegram/webhook")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"update_id\":1}"))
			.andExpect(status().isNotFound());
	}
}
