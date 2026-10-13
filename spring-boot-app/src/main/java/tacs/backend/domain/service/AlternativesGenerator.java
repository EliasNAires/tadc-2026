package tacs.backend.domain.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.BusinessTime;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.VotingOptionSource;

/**
 * Genera opciones KEEP + AUTOMATIC.
 * Defaults E2 (§10 pendiente): máx. 3 slots AUTOMATIC, granularidad horaria
 * dentro de [allowedFrom, allowedTo], acotados por maxDaysAfter.
 */
public final class AlternativesGenerator {

	public static final int MAX_AUTOMATIC_OPTIONS = 3;

	private AlternativesGenerator() {
	}

	public static List<VotingOption> generate(Activity activity) {
		List<VotingOption> options = new ArrayList<>();
		options.add(new VotingOption(UUID.randomUUID(), activity.getScheduledAt(), VotingOptionSource.KEEP));

		LocalTime from = activity.getAllowedFrom() != null ? activity.getAllowedFrom() : LocalTime.of(9, 0);
		LocalTime to = activity.getAllowedTo() != null ? activity.getAllowedTo() : LocalTime.of(20, 0);
		if (!to.isAfter(from)) {
			return options;
		}

		Instant scheduledAt = activity.getScheduledAt();
		LocalDate startDay = scheduledAt.atZone(BusinessTime.ZONE).toLocalDate();
		int maxDays = Math.max(activity.getMaxDaysAfter(), 0);
		int automaticCount = 0;

		for (int dayOffset = 0; dayOffset <= maxDays && automaticCount < MAX_AUTOMATIC_OPTIONS; dayOffset++) {
			LocalDate day = startDay.plusDays(dayOffset);
			for (LocalTime slot = from; !slot.isAfter(to); slot = slot.plusHours(1)) {
				Instant proposedAt = LocalDateTime.of(day, slot).atZone(BusinessTime.ZONE).toInstant();
				if (!proposedAt.equals(scheduledAt) && !proposedAt.isBefore(scheduledAt)) {
					options.add(new VotingOption(UUID.randomUUID(), proposedAt, VotingOptionSource.AUTOMATIC));
					automaticCount++;
					if (automaticCount >= MAX_AUTOMATIC_OPTIONS) {
						break;
					}
				}
				if (slot.getHour() == 23) {
					break;
				}
			}
		}
		return options;
	}

	public static boolean isWithinPolicy(Activity activity, Instant proposedAt) {
		if (proposedAt == null || activity.getScheduledAt() == null) {
			return false;
		}
		if (proposedAt.isBefore(activity.getScheduledAt())) {
			return false;
		}
		Instant max = activity.getScheduledAt().plusSeconds(Math.max(activity.getMaxDaysAfter(), 0) * 86400L);
		if (proposedAt.isAfter(max)) {
			return false;
		}
		LocalTime time = proposedAt.atZone(BusinessTime.ZONE).toLocalTime().withSecond(0).withNano(0);
		LocalTime from = activity.getAllowedFrom() != null ? activity.getAllowedFrom() : LocalTime.of(9, 0);
		LocalTime to = activity.getAllowedTo() != null ? activity.getAllowedTo() : LocalTime.of(20, 0);
		return !time.isBefore(from) && !time.isAfter(to);
	}
}
