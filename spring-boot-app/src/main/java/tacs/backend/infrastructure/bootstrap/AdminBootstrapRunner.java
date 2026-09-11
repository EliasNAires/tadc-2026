package tacs.backend.infrastructure.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.AdminBootstrapService;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

	private final AdminBootstrapService adminBootstrapService;

	public AdminBootstrapRunner(AdminBootstrapService adminBootstrapService) {
		this.adminBootstrapService = adminBootstrapService;
	}

	@Override
	public void run(ApplicationArguments args) {
		adminBootstrapService.ensureFirstAdmin();
	}
}
