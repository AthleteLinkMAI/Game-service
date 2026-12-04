package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.VoteDto;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.PlayerSportStats;
import team.anonyms.athletelink.gameservice.entities.RequestStatusOutbox;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.entities.Vote;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.PlayerSportStatsRepository;
import team.anonyms.athletelink.gameservice.repositories.RequestStatusOutboxRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;
import team.anonyms.athletelink.gameservice.repositories.VoteRepository;
import team.anonyms.athletelink.gameservice.ranks.RankTiers;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VoteService {
    private final VoteRepository voteRepository;
    private final ShortActivityRequestRepository requestRepository;
    private final ShortRequestParticipantRepository participantRepository;
    private final RoundResultRepository roundResultRepository;
    private final PlayerRoundResultRepository playerRoundResultRepository;
    private final PlayerSportStatsRepository statsRepository;
    private final RequestStatusOutboxRepository outboxRepository;

    @Transactional
    public void castVote(UUID userId, VoteToCreateDto dto) {
        if (userId == null || dto == null || dto.activityRequestId() == null
                || dto.roundNumber() == null || dto.roundNumber() < 1
                || dto.is_agreed() == null) {
            throw new IllegalArgumentException("Request, round, voter and decision are required");
        }
        ShortActivityRequest request = requestRepository.findByIdForUpdate(dto.activityRequestId())
                .orElseThrow(() -> new ResourceNotFoundException("Activity request not found"));
        if (dto.roundNumber() > request.getNumberOfRounds()) {
            throw new IllegalArgumentException("Round number exceeds the planned number of rounds");
        }
        ShortRequestParticipant voter = requireParticipant(dto.activityRequestId(), userId);
        var round = roundResultRepository.findByActivityRequestIdAndRoundNumber(
                        dto.activityRequestId(), dto.roundNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Round result not found"));
        if (!playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(
                round.getId(), voter.getRequestParticipantId())) {
            throw new ForbiddenException("Only players in this round may vote");
        }
        var existing = voteRepository.findByActivityRequestIdAndRoundNumberAndVoterId(
                dto.activityRequestId(), dto.roundNumber(), voter.getRequestParticipantId());
        if (existing.isPresent()) {
            if (existing.get().isAgreed() == dto.is_agreed()) {
                return;
            }
            throw new ConflictException("This player has already voted differently");
        }
        if (request.getStatus() != RequestStatus.ACTIVE) {
            throw new ConflictException("The game is already finished");
        }
        if (round.getStatus() != GameResultStatus.PENDING) {
            throw new ConflictException("Voting is closed for this round");
        }
        voteRepository.saveAndFlush(Vote.builder()
                .activityRequestId(dto.activityRequestId())
                .roundNumber(dto.roundNumber())
                .voterId(voter.getRequestParticipantId())
                .isAgreed(dto.is_agreed())
                .build());
        resolveRoundIfVotingComplete(request, round.getId(), dto.roundNumber());
    }

    private void resolveRoundIfVotingComplete(ShortActivityRequest request, UUID roundId, int roundNumber) {
        List<PlayerRoundResult> playerResults = playerRoundResultRepository.findAllByRoundResult_Id(roundId);
        if (playerResults.isEmpty()) {
            throw new IllegalStateException("A round must contain at least one player");
        }
        Set<UUID> playerIds = playerResults.stream().map(PlayerRoundResult::getRequestParticipantId)
                .collect(Collectors.toSet());
        List<Vote> votes = voteRepository.findAllByActivityRequestIdAndRoundNumber(
                request.getActivityRequestId(), roundNumber).stream()
                .filter(vote -> playerIds.contains(vote.getVoterId())).toList();
        if (votes.size() != playerResults.size()) {
            return;
        }

        var round = roundResultRepository.findByActivityRequestIdAndRoundNumber(
                request.getActivityRequestId(), roundNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Round result not found"));
        long yesVotes = votes.stream().filter(Vote::isAgreed).count();
        long margin = yesVotes - (votes.size() - yesVotes);
        if (margin >= 2) {
            confirmRound(request, round, playerResults);
        } else if (margin <= -2) {
            // clearly rejected (e.g. 0:2): the organizer enters the result again and everyone re-votes
            discardRound(round);
        } else {
            // a margin of one vote or less is a conflict that an admin resolves
            round.setStatus(GameResultStatus.DISPUTED);
        }
    }

    /** Removes a round with its votes, so the organizer can submit its result again. */
    public void discardRound(RoundResult round) {
        voteRepository.deleteAll(voteRepository.findAllByActivityRequestIdAndRoundNumber(
                round.getActivityRequestId(), round.getRoundNumber()));
        playerRoundResultRepository.deleteAll(playerRoundResultRepository.findAllByRoundResult_Id(round.getId()));
        roundResultRepository.delete(round);
    }

    /** Applies the round's rating changes, confirms it and completes the request after its last round. */
    public void confirmRound(ShortActivityRequest request, RoundResult round, List<PlayerRoundResult> playerResults) {
        applyConfirmedResult(request.getSportId(), playerResults);
        round.setStatus(GameResultStatus.CONFIRMED);
        roundResultRepository.flush();
        List<RoundResult> rounds =
                roundResultRepository.findAllByActivityRequestIdOrderByRoundNumberAsc(
                        request.getActivityRequestId());
        if (rounds.size() == request.getNumberOfRounds()
                && rounds.stream().allMatch(item -> item.getStatus() == GameResultStatus.CONFIRMED)
                && request.getStatus() == RequestStatus.ACTIVE) {
            request.setStatus(RequestStatus.COMPLETED);
            outboxRepository.save(RequestStatusOutbox.builder()
                    .eventId(UUID.randomUUID())
                    .requestId(request.getActivityRequestId())
                    .status(RequestStatus.COMPLETED)
                    .build());
        }
    }

    private void applyConfirmedResult(String sportId, List<PlayerRoundResult> playerResults) {
        Map<UUID, PlayerSportStats> statsByUser = new HashMap<>();
        Map<UUID, Integer> scoresBeforeRound = new HashMap<>();
        Map<UUID, PlayerRoundResult> resultByUser = new HashMap<>();
        List<UUID> userIds = playerResults.stream()
                .map(result -> {
                    UUID userId = participantRepository.findById(result.getRequestParticipantId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Request participant not found")).getUserId();
                    resultByUser.put(userId, result);
                    return userId;
                })
                .sorted(Comparator.naturalOrder()).toList();

        for (UUID userId : userIds) {
            statsRepository.insertIfAbsent(UUID.randomUUID(), userId, sportId, RankTiers.INITIAL_SCORE);
            PlayerSportStats stats = statsRepository.findByUserIdAndSportIdForUpdate(userId, sportId)
                    .orElseThrow(() -> new IllegalStateException("Player statistics not found"));
            statsByUser.put(userId, stats);
            scoresBeforeRound.put(userId, stats.getScore());
        }

        for (UUID userId : userIds) {
            PlayerRoundResult result = resultByUser.get(userId);
            int oldScore = scoresBeforeRound.get(userId);
            double opponentAverage = scoresBeforeRound.entrySet().stream()
                    .filter(candidate -> !candidate.getKey().equals(userId))
                    .mapToInt(Map.Entry::getValue).average().orElse(oldScore);
            int change = RatingCalculator.change(oldScore, opponentAverage, result.getOutcome());
            result.setRatingChange(change);
            PlayerSportStats stats = statsByUser.get(userId);
            stats.setScore(oldScore + change);
            switch (result.getOutcome()) {
                case WIN -> stats.setWins(stats.getWins() + 1);
                case LOSS -> stats.setLosses(stats.getLosses() + 1);
                case DRAW -> stats.setDraws(stats.getDraws() + 1);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<VoteDto> getVotes(UUID userId, UUID requestId) {
        if (userId == null || requestId == null) {
            throw new IllegalArgumentException("User ID and activity request ID are required");
        }
        requireRequest(requestId);
        requireParticipant(requestId, userId);
        return toVoteDtos(requestId,
                voteRepository.findAllByActivityRequestIdOrderByRoundNumberAscIdAsc(requestId));
    }

    /** Votes are stored per request participant; clients identify voters by user ID. */
    public List<VoteDto> toVoteDtos(UUID requestId, List<Vote> votes) {
        Map<UUID, UUID> userIdByParticipantId = participantRepository.findAllByActivityRequestId(requestId)
                .stream()
                .collect(Collectors.toMap(ShortRequestParticipant::getRequestParticipantId,
                        ShortRequestParticipant::getUserId));
        return votes.stream()
                .map(vote -> new VoteDto(vote.getId(), vote.getActivityRequestId(), vote.getRoundNumber(),
                        userIdByParticipantId.get(vote.getVoterId()), vote.isAgreed()))
                .toList();
    }

    private ShortActivityRequest requireRequest(UUID requestId) {
        return requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity request not found"));
    }

    private ShortRequestParticipant requireParticipant(UUID requestId, UUID userId) {
        return participantRepository.findByActivityRequestIdAndUserId(requestId, userId)
                .orElseThrow(() -> new ForbiddenException("User is not a participant of this request"));
    }
}
