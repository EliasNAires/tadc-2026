package tacs.backend.api.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record CastVoteRequest(@NotNull UUID optionExternalId) {
}
