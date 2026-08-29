package tacs.backend.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.VotingOptionSource;

class AlternativesGeneratorTest {

	@Test
	void generate_incluyeKeepYHastaTresAutomaticas() {
		Activity activity = activity(Instant.parse("2027-01-04T10:00:00Z"), LocalTime.of(9, 0), LocalTime.of(20, 0), 7);

		List<VotingOption> options = AlternativesGenerator.generate(activity);

		long keepCount = options.stream().filter(o -> o.getSource() == VotingOptionSource.KEEP).count();
		long automaticCount = options.stream().filter(o -> o.getSource() == VotingOptionSource.AUTOMATIC).count();
		assertThat(keepCount).isEqualTo(1);
		assertThat(automaticCount).isEqualTo(AlternativesGenerator.MAX_AUTOMATIC_OPTIONS);
		assertThat(options.get(0).getSource()).isEqualTo(VotingOptionSource.KEEP);
	}

	@Test
	void generate_respetaMaxDaysAfterChico() {
		// scheduledAt a las 20:00 (último slot del día); con maxDaysAfter=0 no hay ningún
		// slot AUTOMATIC posible el mismo día porque no puede repetir el horario original.
		Activity activity = activity(Instant.parse("2027-01-04T20:00:00Z"), LocalTime.of(9, 0), LocalTime.of(20, 0), 0);

		List<VotingOption> options = AlternativesGenerator.generate(activity);

		assertThat(options).hasSize(1);
		assertThat(options.get(0).getSource()).isEqualTo(VotingOptionSource.KEEP);
	}

	@Test
	void generate_soloKeepSiAllowedToNoEsPosteriorAAllowedFrom() {
		Activity activity = activity(Instant.parse("2027-01-04T10:00:00Z"), LocalTime.of(20, 0), LocalTime.of(9, 0), 7);

		List<VotingOption> options = AlternativesGenerator.generate(activity);

		assertThat(options).hasSize(1);
		assertThat(options.get(0).getSource()).isEqualTo(VotingOptionSource.KEEP);
	}

	private static Activity activity(Instant scheduledAt, LocalTime allowedFrom, LocalTime allowedTo, int maxDaysAfter) {
		Activity activity = new Activity();
		activity.setScheduledAt(scheduledAt);
		activity.setAllowedFrom(allowedFrom);
		activity.setAllowedTo(allowedTo);
		activity.setMaxDaysAfter(maxDaysAfter);
		return activity;
	}
}
