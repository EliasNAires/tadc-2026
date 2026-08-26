package tacs.backend.api.dto.request;

import java.time.Instant;

import jakarta.validation.constraints.NotNull;

public record AddReschedulingOptionRequest(@NotNull Instant proposedAt) {
}
