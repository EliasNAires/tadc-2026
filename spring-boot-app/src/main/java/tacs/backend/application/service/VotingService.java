package tacs.backend.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import tacs.backend.domain.DomainException;
import tacs.backend.domain.model.Activity;
import tacs.backend.domain.model.ActivityStatus;
import tacs.backend.domain.model.NotificationType;
import tacs.backend.domain.model.Vote;
import tacs.backend.domain.model.Voting;
import tacs.backend.domain.model.VotingOption;
import tacs.backend.domain.model.VotingOptionSource;
import tacs.backend.domain.model.VotingStatus;
import tacs.backend.domain.port.ActivityRepository;
import tacs.backend.domain.port.VoteRepository;
import tacs.backend.domain.port.VotingRepository;
import tacs.backend.domain.service.AlternativesGenerator;
import tacs.backend.domain.service.QuorumPolicy;

@Service
public class VotingService {

	private static final int MAX_RETRIES = 1;

	private final VotingRepository votingRepository;
	private final VoteRepository voteRepository;
	private final ActivityRepository activityRepository;
	private final NotificationService notificationService;
	private final Clock clock;

	public VotingService(
		VotingRepository votingRepository,
		VoteRepository voteRepository,
		ActivityRepository activityRepository,
		NotificationService notificationService,
		Clock clock
	) {
		this.votingRepository = votingRepository;
		this.voteRepository = voteRepository;
		this.activityRepository = activityRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	public Optional<Voting> openVotingForUnfavorableWeather(Activity activity) {
		if (votingRepository.findOpenByActivityId(activity.getId()).isPresent()) {
			return Optional.empty();
		}

		Instant now = Instant.now(clock);
		Voting voting = new Voting();
		voting.setActivityId(activity.getId());
		voting.setStatus(VotingStatus.OPEN);
		voting.setOpenedAt(now);
		voting.setClosesAt(activity.getScheduledAt().minus(activity.getVotingClosesHoursBefore(), ChronoUnit.HOURS));
		voting.setRequiredQuorum(activity.getRequiredQuorum());
		voting.setOptions(AlternativesGenerator.generate(activity));
		Voting saved = votingRepository.save(voting);

		notificationService.emitToParticipants(activity, NotificationType.UNFAVORABLE_WEATHER, saved.getId());
		notificationService.emitToParticipants(activity, NotificationType.VOTING_OPENED, saved.getId());
		return Optional.of(saved);
	}

	public Voting getOpenByActivityExternalId(UUID activityExternalId) {
		Activity activity = activityRepository.findByExternalId(activityExternalId)
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
		return votingRepository.findOpenByActivityId(activity.getId())
			.orElseThrow(() -> new DomainException(
				"OPEN_VOTING_NOT_FOUND",
				"La actividad no posee una votación abierta.",
				404
			));
	}

	public ManualOptionResult addManualOption(UUID activityExternalId, Instant proposedAt, UUID organizerUserId) {
		for (int attempt = 0; ; attempt++) {
			try {
				return doAddManualOption(activityExternalId, proposedAt, organizerUserId);
			}
			catch (OptimisticLockingFailureException ex) {
				if (attempt >= MAX_RETRIES) {
					throw new DomainException(
						"CONCURRENT_MODIFICATION",
						"La votación fue modificada por otro usuario. Intentá de nuevo.",
						409
					);
				}
			}
		}
	}

	private ManualOptionResult doAddManualOption(UUID activityExternalId, Instant proposedAt, UUID organizerUserId) {
		Activity activity = activityRepository.findByExternalId(activityExternalId)
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
		if (!organizerUserId.equals(activity.getOrganizerId())) {
			throw new DomainException("ORGANIZER_REQUIRED", "Solo el organizador puede agregar alternativas.", 403);
		}
		Voting voting = votingRepository.findOpenByActivityId(activity.getId())
			.orElseThrow(() -> new DomainException("VOTING_NOT_FOUND", "No se encontró una votación abierta.", 404));
		requireOpen(voting);
		if (!AlternativesGenerator.isWithinPolicy(activity, proposedAt)) {
			throw new DomainException(
				"RESCHEDULING_OPTION_OUTSIDE_POLICY",
				"La alternativa queda fuera de la política de reprogramación.",
				409
			);
		}

		VotingOption option = new VotingOption(UUID.randomUUID(), proposedAt, VotingOptionSource.MANUAL);
		List<VotingOption> options = new ArrayList<>(voting.getOptions());
		options.add(option);
		voting.setOptions(options);
		Voting saved = votingRepository.save(voting);
		return new ManualOptionResult(saved, option);
	}

	public VotingDetail getVotingDetail(UUID votingExternalId, UUID userId) {
		Voting voting = requireVoting(votingExternalId);
		Activity activity = requireActivity(voting.getActivityId());
		requireParticipant(activity, userId);

		Map<UUID, Long> counts = QuorumPolicy.countVotes(voteRepository.findByVotingId(voting.getId()));
		UUID currentUserOption = voteRepository.findByVotingIdAndUserId(voting.getId(), userId)
			.map(Vote::getOptionExternalId)
			.orElse(null);

		List<OptionWithCount> options = voting.getOptions().stream()
			.map(option -> new OptionWithCount(
				option.getExternalId(),
				option.getProposedAt(),
				option.getSource().name(),
				counts.getOrDefault(option.getExternalId(), 0L)
			))
			.toList();

		return new VotingDetail(
			voting.getExternalId(),
			activity.getExternalId(),
			voting.getStatus().name(),
			voting.getOpenedAt(),
			voting.getClosesAt(),
			voting.getRequiredQuorum(),
			options,
			currentUserOption,
			voting.getWinnerOptionExternalId()
		);
	}

	public VoteResult castVote(UUID votingExternalId, UUID optionExternalId, UUID userId) {
		try {
			return doCastVote(votingExternalId, optionExternalId, userId);
		}
		catch (DuplicateKeyException ex) {
			// Otro request del mismo usuario insertó primero: el reintento encuentra ese voto y lo actualiza.
			return doCastVote(votingExternalId, optionExternalId, userId);
		}
	}

	private VoteResult doCastVote(UUID votingExternalId, UUID optionExternalId, UUID userId) {
		Voting voting = requireVoting(votingExternalId);
		requireOpen(voting);
		Activity activity = requireActivity(voting.getActivityId());
		requireParticipant(activity, userId);

		boolean optionExists = voting.getOptions().stream()
			.anyMatch(option -> optionExternalId.equals(option.getExternalId()));
		if (!optionExists) {
			throw new DomainException("VOTING_OPTION_NOT_FOUND", "La opción indicada no pertenece a la votación.", 404);
		}

		Instant now = Instant.now(clock);
		Optional<Vote> existing = voteRepository.findByVotingIdAndUserId(voting.getId(), userId);
		if (existing.isPresent()) {
			Vote vote = existing.get();
			vote.setOptionExternalId(optionExternalId);
			vote.setUpdatedAt(now);
			Vote saved = voteRepository.save(vote);
			return new VoteResult(saved, false);
		}

		Vote vote = new Vote();
		vote.setVotingId(voting.getId());
		vote.setUserId(userId);
		vote.setOptionExternalId(optionExternalId);
		vote.setCreatedAt(now);
		vote.setUpdatedAt(now);
		Vote saved = voteRepository.save(vote);
		return new VoteResult(saved, true);
	}

	public VotingResults getResults(UUID votingExternalId, UUID userId) {
		Voting voting = requireVoting(votingExternalId);
		Activity activity = requireActivity(voting.getActivityId());
		requireParticipant(activity, userId);

		Map<UUID, Long> counts = QuorumPolicy.countVotes(voteRepository.findByVotingId(voting.getId()));
		List<OptionWithCount> options = voting.getOptions().stream()
			.map(option -> new OptionWithCount(
				option.getExternalId(),
				option.getProposedAt(),
				option.getSource().name(),
				counts.getOrDefault(option.getExternalId(), 0L)
			))
			.toList();

		return new VotingResults(
			voting.getExternalId(),
			voting.getStatus().name(),
			options,
			voting.getWinnerOptionExternalId()
		);
	}

	public void closeExpiredVotings() {
		Instant now = Instant.now(clock);
		for (Voting voting : votingRepository.findByStatus(VotingStatus.OPEN)) {
			if (voting.getClosesAt() != null && !voting.getClosesAt().isAfter(now)) {
				closeVoting(voting);
			}
		}
	}

	private void closeVoting(Voting voting) {
		if (voting.getStatus() != VotingStatus.OPEN) {
			return;
		}

		List<Vote> votes = voteRepository.findByVotingId(voting.getId());
		UUID winnerId = QuorumPolicy.resolveWinner(voting, votes);
		voting.setWinnerOptionExternalId(winnerId);
		voting.setStatus(VotingStatus.RESOLVED);
		try {
			votingRepository.save(voting);
		}
		catch (OptimisticLockingFailureException ex) {
			// Cambió mientras se cerraba (p. ej. alternativa manual): la próxima corrida la resuelve con datos frescos.
			return;
		}

		Activity activity = activityRepository.findById(voting.getActivityId()).orElse(null);
		if (activity == null || activity.getStatus() == ActivityStatus.CANCELADA) {
			return;
		}

		Instant now = Instant.now(clock);
		if (winnerId == null) {
			activity.setStatus(ActivityStatus.CANCELADA);
			activity.setUpdatedAt(now);
			activityRepository.save(activity);
			notificationService.emitToParticipants(activity, NotificationType.CANCELLED, voting.getId());
			return;
		}

		VotingOption winner = voting.getOptions().stream()
			.filter(option -> winnerId.equals(option.getExternalId()))
			.findFirst()
			.orElse(null);

		if (winner == null) {
			activity.setStatus(ActivityStatus.CANCELADA);
			activity.setUpdatedAt(now);
			activityRepository.save(activity);
			notificationService.emitToParticipants(activity, NotificationType.CANCELLED, voting.getId());
			return;
		}

		if (winner.getSource() == VotingOptionSource.KEEP) {
			activity.setUpdatedAt(now);
			activityRepository.save(activity);
			notificationService.emitToParticipants(activity, NotificationType.MAINTAINED, voting.getId());
			return;
		}

		activity.setScheduledAt(winner.getProposedAt());
		activity.setStatus(ActivityStatus.REPROGRAMADA);
		activity.setUpdatedAt(now);
		activityRepository.save(activity);
		notificationService.emitToParticipants(activity, NotificationType.RESCHEDULED, voting.getId());
	}

	private Voting requireVoting(UUID externalId) {
		return votingRepository.findByExternalId(externalId)
			.orElseThrow(() -> new DomainException("VOTING_NOT_FOUND", "No se encontró la votación solicitada.", 404));
	}

	private void requireOpen(Voting voting) {
		boolean expired = voting.getClosesAt() != null && !voting.getClosesAt().isAfter(Instant.now(clock));
		if (voting.getStatus() != VotingStatus.OPEN || expired) {
			throw new DomainException("VOTING_NOT_OPEN", "La votación no está abierta.", 409);
		}
	}

	private Activity requireActivity(String activityId) {
		return activityRepository.findById(activityId)
			.orElseThrow(() -> new DomainException("ACTIVITY_NOT_FOUND", "No se encontró la actividad solicitada.", 404));
	}

	private static void requireParticipant(Activity activity, UUID userId) {
		boolean participant = activity.getParticipants().stream()
			.anyMatch(p -> userId.equals(p.getUserId()));
		if (!participant) {
			throw new DomainException("PARTICIPANT_REQUIRED", "Se requiere ser participante de la actividad.", 403);
		}
	}

	public record ManualOptionResult(Voting voting, VotingOption option) {
	}

	public record OptionWithCount(UUID externalId, Instant proposedAt, String source, long votesCount) {
	}

	public record VotingDetail(
		UUID externalId,
		UUID activityExternalId,
		String status,
		Instant openedAt,
		Instant closesAt,
		int requiredQuorum,
		List<OptionWithCount> options,
		UUID currentUserOptionExternalId,
		UUID winnerOptionExternalId
	) {
	}

	public record VoteResult(Vote vote, boolean created) {
	}

	public record VotingResults(
		UUID votingExternalId,
		String status,
		List<OptionWithCount> options,
		UUID winnerOptionExternalId
	) {
	}
}
