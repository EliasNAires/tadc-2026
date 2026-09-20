package tacs.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@SpringBootTest
class SchedulingConfigTest {

	@Autowired
	private ThreadPoolTaskScheduler taskScheduler;

	@Test
	void taskScheduler_tienePoolDeCuatroHilos() {
		assertThat(taskScheduler.getPoolSize()).isEqualTo(4);
	}

	@Test
	void taskScheduler_ejecutaTareasEnParaleloSinBloquearse() throws InterruptedException {
		int taskCount = 4;
		CountDownLatch allStarted = new CountDownLatch(taskCount);
		CountDownLatch release = new CountDownLatch(1);

		for (int i = 0; i < taskCount; i++) {
			taskScheduler.execute(() -> {
				allStarted.countDown();
				try {
					release.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
		}

		boolean allStartedInTime = allStarted.await(2, TimeUnit.SECONDS);
		release.countDown();

		assertThat(allStartedInTime)
			.as("las %d tareas deberían arrancar en paralelo, no encolarse detrás de una sola bloqueada", taskCount)
			.isTrue();
	}
}
