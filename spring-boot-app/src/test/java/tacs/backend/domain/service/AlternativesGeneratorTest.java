package tacs.backend.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.VotingOptionSource;

class AlternativesGeneratorTest {

	@Test
	void generate_incluyeKeepYHastaTresAutomaticas() {
		// 13:00Z = 10:00 de Buenos Aires (ADR-047)
		Activity activity = activity(Instant.parse("2027-01-04T13:00:00Z"), LocalTime.of(9, 0), LocalTime.of(20, 0), 7);

		List<VotingOption> options = AlternativesGenerator.generate(activity);

		long keepCount = options.stream().filter(o -> o.getSource() == VotingOptionSource.KEEP).count();
		long automaticCount = options.stream().filter(o -> o.getSource() == VotingOptionSource.AUTOMATIC).count();
		assertThat(keepCount).isEqualTo(1);
		assertThat(automaticCount).isEqualTo(AlternativesGenerator.MAX_AUTOMATIC_OPTIONS);
		assertThat(options.get(0).getSource()).isEqualTo(VotingOptionSource.KEEP);
	}

	@Test
	void generate_respetaMaxDaysAfterChico() {
		// scheduledAt a las 20:00 de Buenos Aires (23:00Z, último slot del día); con maxDaysAfter=0
		// no hay ningún slot AUTOMATIC posible el mismo día porque no puede repetir el horario original.
		Activity activity = activity(Instant.parse("2027-01-04T23:00:00Z"), LocalTime.of(9, 0), LocalTime.of(20, 0), 0);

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

	@Test
	void generate_alternativasEnHoraLocal() {
		// 12:00Z = 09:00 de Buenos Aires; franja permitida 08:00–10:00 de Buenos Aires (ADR-047)
		Activity activity = activity(Instant.parse("2026-11-14T12:00:00Z"), LocalTime.of(8, 0), LocalTime.of(10, 0), 3);

		List<VotingOption> automatic = AlternativesGenerator.generate(activity).stream()
			.filter(o -> o.getSource() == VotingOptionSource.AUTOMATIC)
			.toList();

		assertThat(automatic).extracting(VotingOption::getProposedAt).containsExactly(
			Instant.parse("2026-11-14T13:00:00Z"),
			Instant.parse("2026-11-15T11:00:00Z"),
			Instant.parse("2026-11-15T12:00:00Z")
		);
		assertThat(automatic).allSatisfy(o -> {
			LocalTime local = o.getProposedAt().atZone(BusinessTime.ZONE).toLocalTime();
			assertThat(local).isBetween(LocalTime.of(8, 0), LocalTime.of(10, 0));
		});
	}

	@Test
	void isWithinPolicy_interpretaHorarioEnHoraLocal() {
		Activity activity = activity(Instant.parse("2026-11-14T12:00:00Z"), LocalTime.of(8, 0), LocalTime.of(10, 0), 3);

		// 09:00 de Buenos Aires
		assertThat(AlternativesGenerator.isWithinPolicy(activity, Instant.parse("2026-11-15T12:00:00Z"))).isTrue();
		// 07:00 de Buenos Aires (10:00Z)
		assertThat(AlternativesGenerator.isWithinPolicy(activity, Instant.parse("2026-11-15T10:00:00Z"))).isFalse();
		// 11:00 de Buenos Aires (14:00Z)
		assertThat(AlternativesGenerator.isWithinPolicy(activity, Instant.parse("2026-11-15T14:00:00Z"))).isFalse();
		// Guarda: leído en UTC ese instante cae dentro de la franja, así que el test distingue las dos interpretaciones.
		assertThat(Instant.parse("2026-11-15T10:00:00Z").atZone(ZoneOffset.UTC).toLocalTime())
			.isBetween(LocalTime.of(8, 0), LocalTime.of(10, 0));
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
