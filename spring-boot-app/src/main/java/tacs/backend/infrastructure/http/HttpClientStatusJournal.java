package tacs.backend.infrastructure.http;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tacs.backend.domain.port.HttpClientStatusRepository;

@Component
public class HttpClientStatusJournal {

	private static final Logger log = LoggerFactory.getLogger(HttpClientStatusJournal.class);

	public HttpClientStatusJournal(
		HttpClientPolicyRegistry registry,
		HttpClientStatusRepository repository,
		Clock clock
	) {
		registry.addStateListener((name, state) -> {
			try {
				repository.append(Instant.now(clock), name, state);
			}
			catch (RuntimeException ex) {
				log.warn("No se pudo persistir el estado de {}: {}", name, ex.getMessage());
			}
		});
	}
}
