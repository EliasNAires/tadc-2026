package tacs.backend.application.query;

import java.time.LocalDate;

public record SearchActivitiesQuery(
	String type,
	String location,
	LocalDate date,
	int page,
	int size
) {
}
