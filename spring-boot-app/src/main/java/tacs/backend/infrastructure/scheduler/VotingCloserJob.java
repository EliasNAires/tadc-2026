package tacs.backend.infrastructure.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tacs.backend.application.service.VotingService;

@Component
public class VotingCloserJob {

	private final VotingService votingService;

	public VotingCloserJob(VotingService votingService) {
		this.votingService = votingService;
	}

	@Scheduled(fixedDelayString = "${plancast.voting-closer.fixed-delay-ms:60000}")
	public void run() {
		votingService.closeExpiredVotings();
	}
}
