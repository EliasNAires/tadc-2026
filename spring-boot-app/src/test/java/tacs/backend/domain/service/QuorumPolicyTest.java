package tacs.backend.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.Vote;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.VotingOptionSource;
import tacs.backend.domain.model.VotingStatus;

class QuorumPolicyTest {

	@Test
	void resolveWinner_reprogramar() {
		VotingOption keep = option(VotingOptionSource.KEEP);
		VotingOption automatic = option(VotingOptionSource.AUTOMATIC);
		Voting voting = voting(1, keep, automatic);

		UUID winner = QuorumPolicy.resolveWinner(voting, List.of(vote(automatic.getExternalId())));
		assertThat(winner).isEqualTo(automatic.getExternalId());
	}

	@Test
	void resolveWinner_mantener() {
		VotingOption keep = option(VotingOptionSource.KEEP);
		VotingOption automatic = option(VotingOptionSource.AUTOMATIC);
		Voting voting = voting(1, keep, automatic);

		UUID winner = QuorumPolicy.resolveWinner(voting, List.of(vote(keep.getExternalId())));
		assertThat(winner).isEqualTo(keep.getExternalId());
	}

	@Test
	void resolveWinner_sinQuorum() {
		VotingOption keep = option(VotingOptionSource.KEEP);
		VotingOption automatic = option(VotingOptionSource.AUTOMATIC);
		Voting voting = voting(2, keep, automatic);

		UUID winner = QuorumPolicy.resolveWinner(voting, List.of(vote(automatic.getExternalId())));
		assertThat(winner).isNull();
	}

	@Test
	void resolveWinner_empateConQuorum() {
		VotingOption keep = option(VotingOptionSource.KEEP);
		VotingOption automatic = option(VotingOptionSource.AUTOMATIC);
		Voting voting = voting(1, keep, automatic);

		UUID winner = QuorumPolicy.resolveWinner(
			voting,
			List.of(vote(keep.getExternalId()), vote(automatic.getExternalId()))
		);
		assertThat(winner).isNull();
	}

	@Test
	void alternativesGenerator_keepPlusMaxThreeAutomatic() {
		Activity activity = new Activity();
		activity.setScheduledAt(Instant.parse("2026-09-01T15:00:00Z"));
		activity.setMaxDaysAfter(7);
		activity.setAllowedFrom(LocalTime.of(9, 0));
		activity.setAllowedTo(LocalTime.of(20, 0));
		activity.setWarningAnticipation(Duration.ofHours(24));

		List<VotingOption> options = AlternativesGenerator.generate(activity);
		assertThat(options.getFirst().getSource()).isEqualTo(VotingOptionSource.KEEP);
		assertThat(options.getFirst().getProposedAt()).isEqualTo(activity.getScheduledAt());
		long automatic = options.stream().filter(o -> o.getSource() == VotingOptionSource.AUTOMATIC).count();
		assertThat(automatic).isBetween(1L, 3L);
		assertThat(options).hasSize((int) automatic + 1);
	}

	private static VotingOption option(VotingOptionSource source) {
		return new VotingOption(UUID.randomUUID(), Instant.now().plus(2, ChronoUnit.DAYS), source);
	}

	private static Voting voting(int quorum, VotingOption... options) {
		Voting voting = new Voting();
		voting.setStatus(VotingStatus.OPEN);
		voting.setRequiredQuorum(quorum);
		voting.setOptions(List.of(options));
		return voting;
	}

	private static Vote vote(UUID optionExternalId) {
		Vote vote = new Vote();
		vote.setOptionExternalId(optionExternalId);
		vote.setUserId(UUID.randomUUID().toString());
		return vote;
	}
}
