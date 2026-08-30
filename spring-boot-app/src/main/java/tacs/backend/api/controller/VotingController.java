package tacs.backend.api.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.CastVoteRequest;
import tacs.backend.api.dto.response.ApiErrorResponse;
import tacs.backend.api.dto.response.OpenVotingResponse;
import tacs.backend.api.dto.response.VoteResponse;
import tacs.backend.api.dto.response.VotingDetailResponse;
import tacs.backend.api.dto.response.VotingOptionResponse;
import tacs.backend.api.dto.response.VotingResultsResponse;
import tacs.backend.application.service.VotingService;
import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.User;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.infrastructure.security.CurrentUser;

@RestController
@RequestMapping("/api/votings")
@SecurityRequirement(name = "bearerAuth")
public class VotingController {

	private final VotingService votingService;
	private final ActivityRepository activityRepository;

	public VotingController(
		VotingService votingService,
		ActivityRepository activityRepository
	) {
		this.votingService = votingService;
		this.activityRepository = activityRepository;
	}

	@GetMapping("/open")
	@Operation(summary = "Obtener votación abierta de una actividad")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Votacion abierta de la actividad"),
		@ApiResponse(responseCode = "400", description = "INVALID_QUERY_PARAMETER",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "ACTIVITY_NOT_FOUND, OPEN_VOTING_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public OpenVotingResponse getOpen(@RequestParam("activity") UUID activityExternalId) {
		Voting voting = votingService.getOpenByActivityExternalId(activityExternalId);
		Activity activity = activityRepository.findById(voting.getActivityId())
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
		return new OpenVotingResponse(
			voting.getExternalId(),
			activity.getExternalId(),
			voting.getStatus().name(),
			voting.getOpenedAt(),
			voting.getClosesAt(),
			voting.getRequiredQuorum(),
			voting.getOptions().stream()
				.map(option -> new VotingOptionResponse(
					option.getExternalId(),
					option.getProposedAt(),
					option.getSource().name()
				))
				.toList()
		);
	}

	@GetMapping("/{externalId}")
	@Operation(summary = "Detalle de votación")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Detalle de la votacion con sus opciones"),
		@ApiResponse(responseCode = "403", description = "PARTICIPANT_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "VOTING_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public VotingDetailResponse get(@PathVariable UUID externalId, @CurrentUser User user) {
		VotingService.VotingDetail detail = votingService.getVotingDetail(externalId, user.getId());
		return new VotingDetailResponse(
			detail.externalId(),
			detail.activityExternalId(),
			detail.status(),
			detail.openedAt(),
			detail.closesAt(),
			detail.requiredQuorum(),
			detail.options().stream()
				.map(option -> new VotingOptionResponse(
					option.externalId(),
					option.proposedAt(),
					option.source(),
					option.votesCount()
				))
				.toList(),
			detail.currentUserOptionExternalId()
		);
	}

	@PostMapping("/{externalId}/votes")
	@Operation(summary = "Registrar o cambiar voto")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "Voto registrado por primera vez"),
		@ApiResponse(responseCode = "200", description = "Voto existente actualizado"),
		@ApiResponse(responseCode = "400", description = "VALIDATION_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "403", description = "PARTICIPANT_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "VOTING_NOT_FOUND, VOTING_OPTION_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "409", description = "VOTING_NOT_OPEN",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public ResponseEntity<VoteResponse> vote(
		@PathVariable UUID externalId,
		@Valid @RequestBody CastVoteRequest request,
		@CurrentUser User user
	) {
		VotingService.VoteResult result = votingService.castVote(externalId, request.optionExternalId(), user.getId());
		VoteResponse body = new VoteResponse(
			result.vote().getExternalId(),
			externalId,
			result.vote().getOptionExternalId(),
			result.vote().getCreatedAt(),
			result.vote().getUpdatedAt()
		);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(body);
	}

	@GetMapping("/{externalId}/results")
	@Operation(summary = "Resultados de votación")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "Resultado parcial o final de la votacion"),
		@ApiResponse(responseCode = "403", description = "PARTICIPANT_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "404", description = "VOTING_NOT_FOUND",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class))),
		@ApiResponse(responseCode = "500", description = "INTERNAL_ERROR",
			content = @Content(mediaType = "application/json",
				schema = @Schema(implementation = ApiErrorResponse.class)))
	})
	public VotingResultsResponse results(@PathVariable UUID externalId, @CurrentUser User user) {
		VotingService.VotingResults results = votingService.getResults(externalId, user.getId());
		return new VotingResultsResponse(
			results.votingExternalId(),
			results.status(),
			results.options().stream()
				.map(option -> new VotingResultsResponse.ResultOptionResponse(
					option.externalId(),
					option.proposedAt(),
					option.votesCount()
				))
				.toList(),
			results.winnerOptionExternalId()
		);
	}
}
