package tacs.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class SchedulingConfig {

	private static final int SCHEDULER_POOL_SIZE = 4;

	/**
	 * Pool dedicado para los @Scheduled del proyecto (WeatherMonitorJob, VotingCloserJob,
	 * NotificationDeliveryJob, ActivityReminderJob) para que ninguno bloquee a los demás si
	 * uno se cuelga. Sin este bean, Spring usa un único hilo compartido por default. ADR-044.
	 */
	@Bean
	ThreadPoolTaskScheduler taskScheduler() {
		ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
		scheduler.setPoolSize(SCHEDULER_POOL_SIZE);
		scheduler.setThreadNamePrefix("plancast-scheduler-");
		return scheduler;
	}
}
