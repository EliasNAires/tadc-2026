package tacs.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tacs.backend.domain.port.UserRepository;

@SpringBootTest(properties = "plancast.bootstrap.admin.enabled=false")
class AdminBootstrapDisabledIT {

	@Autowired
	private UserRepository userRepository;

	@Test
	void doesNotCreateAdminWhenDisabled() {
		assertThat(userRepository.findByEmail("admin@plancast.demo")).isEmpty();
	}
}
