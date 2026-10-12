package tacs.backend.infrastructure.persistence.mongodb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import tacs.backend.domain.model.WeatherEvaluationResult;
import tacs.backend.domain.model.WeatherObservation;
import tacs.backend.domain.model.WeatherSource;
import tacs.backend.domain.model.WeatherUsageCounters;
import tacs.backend.domain.port.WeatherObservationRepository;

@SpringBootTest
class WeatherObservationRetentionTest {

	@Autowired
	private WeatherObservationRepository weatherObservationRepository;

	@Autowired
	private MongoIndexConfig mongoIndexConfig;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Test
	void persistirObservacion_incrementaContador() {
		WeatherUsageCounters antes = weatherObservationRepository.getUsageCounters();
		String activityId = "counter-obs-" + UUID.randomUUID();

		weatherObservationRepository.save(observation(activityId, WeatherSource.OPEN_METEO));

		WeatherUsageCounters despues = weatherObservationRepository.getUsageCounters();
		assertThat(despues.total()).isEqualTo(antes.total() + 1);
		assertThat(despues.countFor(WeatherSource.OPEN_METEO)).isEqualTo(antes.countFor(WeatherSource.OPEN_METEO) + 1);
		assertThat(despues.countFor(WeatherSource.OPENWEATHERMAP)).isEqualTo(antes.countFor(WeatherSource.OPENWEATHERMAP));
		assertThat(weatherObservationRepository.findByActivityId(activityId)).hasSize(1);
	}

	@Test
	void incrementoFalla_observacionNoQuedaPersistida() {
		weatherObservationRepository.save(observation("seed-" + UUID.randomUUID(), WeatherSource.CACHE));
		long totalOriginal = weatherObservationRepository.getUsageCounters().total();
		Query contador = Query.query(Criteria.where("_id").is(WeatherUsageCountersDocument.PLATFORM_ID));
		String activityId = "rollback-obs-" + UUID.randomUUID();
		try {
			// $inc sobre un valor no numérico falla dentro de la transacción.
			mongoTemplate.updateFirst(contador, new Update().set("total", "no-numerico"), WeatherUsageCountersDocument.class);

			assertThatThrownBy(() -> weatherObservationRepository.save(observation(activityId, WeatherSource.OPEN_METEO)))
				.isInstanceOf(DataAccessException.class);
		}
		finally {
			mongoTemplate.updateFirst(contador, new Update().set("total", totalOriginal), WeatherUsageCountersDocument.class);
		}

		assertThat(weatherObservationRepository.findByActivityId(activityId)).isEmpty();
		assertThat(weatherObservationRepository.getUsageCounters().total()).isEqualTo(totalOriginal);
	}

	@Test
	void persistirConcurrente_contadorIgualADocumentos() throws Exception {
		long totalAntes = weatherObservationRepository.getUsageCounters().total();
		String activityId = "concurrent-obs-" + UUID.randomUUID();
		int cantidadHilos = 10;
		CountDownLatch largada = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(cantidadHilos);
		List<Future<?>> resultados = new ArrayList<>();
		for (int i = 0; i < cantidadHilos; i++) {
			resultados.add(executor.submit(() -> {
				largada.await(5, TimeUnit.SECONDS);
				return weatherObservationRepository.save(observation(activityId, WeatherSource.OPEN_METEO));
			}));
		}
		largada.countDown();
		for (Future<?> resultado : resultados) {
			resultado.get(30, TimeUnit.SECONDS);
		}
		executor.shutdown();

		assertThat(weatherObservationRepository.findByActivityId(activityId)).hasSize(cantidadHilos);
		assertThat(weatherObservationRepository.getUsageCounters().total()).isEqualTo(totalAntes + cantidadHilos);
	}

	@Test
	void indiceTtl_fetchedAt_conRetentionDefault() {
		assertThat(fetchedAtIndex()).isPresent();
		assertThat(fetchedAtIndex().get().getExpireAfter()).contains(Duration.ofDays(90));
	}

	@Test
	void retentionConfigurado_cambiaExpireAfterSeconds() {
		try {
			mongoIndexConfig.ensureObservationRetentionIndex(Duration.ofHours(1));

			assertThat(fetchedAtIndex().get().getExpireAfter()).contains(Duration.ofHours(1));
		}
		finally {
			mongoIndexConfig.ensureObservationRetentionIndex(Duration.ofDays(90));
		}
		assertThat(fetchedAtIndex().get().getExpireAfter()).contains(Duration.ofDays(90));
	}

	private Optional<IndexInfo> fetchedAtIndex() {
		return mongoTemplate.indexOps(WeatherObservationDocument.class).getIndexInfo().stream()
			.filter(info -> info.isIndexForFields(List.of("fetchedAt")))
			.findFirst();
	}

	private static WeatherObservation observation(String activityId, WeatherSource source) {
		WeatherObservation observation = new WeatherObservation();
		observation.setActivityId(activityId);
		observation.setForecastFor(Instant.now());
		observation.setFetchedAt(Instant.now());
		observation.setRainProbability(BigDecimal.ONE);
		observation.setTemperature(BigDecimal.TEN);
		observation.setWindSpeed(BigDecimal.ONE);
		observation.setEvaluationResult(WeatherEvaluationResult.ACCEPTABLE);
		observation.setSource(source);
		return observation;
	}
}
