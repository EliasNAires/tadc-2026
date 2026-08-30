package tacs.backend.application.query;

import java.util.UUID;

public record GetMyActivitiesQuery(UUID userId, String filter) {
}
