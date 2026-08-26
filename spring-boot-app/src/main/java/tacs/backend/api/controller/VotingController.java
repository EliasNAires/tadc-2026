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
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tacs.backend.api.dto.request.CastVoteRequest;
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
import tacs.backend.infrastructure.security.CurrentUserService;

@RestController
@RequestMapping("/api/votings")
@SecurityRequirement(name = "bearerAuth")
public class VotingController {

	private final VotingService votingService;
	private final ActivityRepository activityRepository;
	private final CurrentUserService currentUserService;

	public VotingController(
		VotingService votingService,
		ActivityRepository activityRepository,
		CurrentUserService currentUserService
	) {
		this.votingService = votingService;
		this.activityRepository = activityRepository;
		this.currentUserService = currentUserService;
	}

	@GetMapping("/open")
	@Operation(summary = "Obtener votación abierta de una actividad")
	public OpenVotingResponse getOpen(@RequestParam("activity") UUID activityExternalId) {
		currentUserService.requireAuthenticated();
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
	public VotingDetailResponse get(@PathVariable UUID externalId) {
		User user = currentUserService.requireUser();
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
	public ResponseEntity<VoteResponse> vote(
		@PathVariable UUID externalId,
		@Valid @RequestBody CastVoteRequest request
	) {
		User user = currentUserService.requireUser();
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
	public VotingResultsResponse results(@PathVariable UUID externalId) {
		User user = currentUserService.requireUser();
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
