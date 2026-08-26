package tacs.backend.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VotingOptionResponse(
	UUID externalId,
	Instant proposedAt,
	String source,
	Long votesCount
) {
	public VotingOptionResponse(UUID externalId, Instant proposedAt, String source) {
		this(externalId, proposedAt, source, null);
	}
}
