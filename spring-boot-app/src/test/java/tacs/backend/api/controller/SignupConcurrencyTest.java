package tacs.backend.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SignupConcurrencyTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Test
	void signup_concurrenteMismoEmail_unSoloAltaYElRestoConflicto() throws Exception {
		String email = "carrera_" + UUID.randomUUID() + "@example.com";
		String body = """
			{
			  "email": "%s",
			  "password": "secret"
			}
			""".formatted(email);

		int cantidadHilos = 10;
		CountDownLatch listosLatch = new CountDownLatch(cantidadHilos);
		CountDownLatch largadaLatch = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(cantidadHilos);
		List<Future<Integer>> resultados = new ArrayList<>();

		for (int i = 0; i < cantidadHilos; i++) {
			resultados.add(executor.submit(() -> {
				listosLatch.countDown();
				largadaLatch.await(5, TimeUnit.SECONDS);
				return mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
					.andReturn()
					.getResponse()
					.getStatus();
			}));
		}

		listosLatch.await(5, TimeUnit.SECONDS);
		largadaLatch.countDown();

		List<Integer> codigosHttp = new ArrayList<>();
		for (Future<Integer> resultado : resultados) {
			codigosHttp.add(resultado.get(30, TimeUnit.SECONDS));
		}
		executor.shutdown();

		// Exactamente un alta; el resto 409 (nunca 500 por la DuplicateKeyException del índice único)
		assertThat(codigosHttp.stream().filter(s -> s == 201).count()).isEqualTo(1);
		assertThat(codigosHttp.stream().filter(s -> s == 409).count()).isEqualTo(cantidadHilos - 1);

		long usuariosConEseEmail = mongoTemplate.count(
			Query.query(Criteria.where("email").is(email)), "users");
		assertThat(usuariosConEseEmail).isEqualTo(1);
	}
}
