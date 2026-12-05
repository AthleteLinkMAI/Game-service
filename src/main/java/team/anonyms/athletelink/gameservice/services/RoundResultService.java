package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.CreateRoundResultDto;
import team.anonyms.athletelink.gameservice.dto.LastGameDto;
import team.anonyms.athletelink.gameservice.dto.PlayerHistoryRow;
import team.anonyms.athletelink.gameservice.dto.PlayerRoundHistoryDto;
import team.anonyms.athletelink.gameservice.dto.RoundResultDetailsDto;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoundResultService {
    private static final int MAX_PAGE_SIZE = 100;

    private final RoundResultRepository roundResultRepository;
    private final PlayerRoundResultRepository playerRoundResultRepository;
    private final ShortActivityRequestRepository requestRepository;
    private final ShortRequestParticipantRepository participantRepository;

    /** A newly submitted round awaits the agreed voting decision. */
    @Transactional
    public RoundResultDetailsDto createRoundResult(UUID organizerId, CreateRoundResultDto dto) {
        validateResult(organizerId, dto);
        ShortActivityRequest request = requestRepository.findById(dto.activityRequestId()).orElseThrow(
                () -> new ResourceNotFoundException("Activity request not found")
        );

        if (!request.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("Only the organizer may submit round results");
        }
        if (request.getStatus() != RequestStatus.ACTIVE) {
            throw new ConflictException("The game is already finished");
        }
        if (dto.roundNumber() > request.getNumberOfRounds()) {
            throw new IllegalArgumentException("Round number exceeds the planned number of rounds");
        }
        if (roundResultRepository.findByActivityRequestIdAndRoundNumber(
                dto.activityRequestId(), dto.roundNumber()).isPresent()) {
            throw new ConflictException("Result for this round already exists");
        }

        List<ShortRequestParticipant> participants = dto.players().stream()
                .map(player -> participantRepository.findByActivityRequestIdAndUserId(
                        dto.activityRequestId(), player.userId()
                        ).orElseThrow(
                                () -> new IllegalArgumentException("Round contains a player outside the request"))
                ).toList();

        RoundResult round = roundResultRepository.saveAndFlush(RoundResult.builder()
                .activityRequestId(dto.activityRequestId())
                .roundNumber(dto.roundNumber())
                .status(GameResultStatus.PENDING)
                .build());

        for (int index = 0; index < dto.players().size(); index++) {
            CreateRoundResultDto.PlayerResultEntry player = dto.players().get(index);
            playerRoundResultRepository.save(PlayerRoundResult.builder()
                    .roundResult(round)
                    .requestParticipantId(participants.get(index).getRequestParticipantId())
                    .outcome(player.outcome())
                    .ratingChange(0)
                    .build());
        }

        return toDetailsDto(round);
    }

    private void validateResult(UUID organizerId, CreateRoundResultDto dto) {
        if (organizerId == null || dto == null || dto.activityRequestId() == null) {
            throw new IllegalArgumentException("Activity request ID is required");
        }
        if (dto.roundNumber() == null || dto.roundNumber() < 1) {
            throw new IllegalArgumentException("Round number must be positive");
        }
        if (dto.players() == null || dto.players().isEmpty()) {
            throw new IllegalArgumentException("At least one player result is required");
        }
        Set<UUID> playerIds = new HashSet<>();
        for (CreateRoundResultDto.PlayerResultEntry player : dto.players()) {
            if (player == null || player.userId() == null || player.outcome() == null) {
                throw new IllegalArgumentException("Each player needs a user ID and an outcome");
            }
            if (!playerIds.add(player.userId())) {
                throw new IllegalArgumentException("A player cannot appear twice in one round");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<RoundResultDetailsDto> getRoundResultsByActivityRequestId(UUID activityRequestId) {
        List<RoundResult> rounds = roundResultRepository
                .findAllByActivityRequestIdOrderByRoundNumberAsc(activityRequestId);
        if (rounds.isEmpty()) {
            throw new ResourceNotFoundException(
                    "Round results not found for activity request: " + activityRequestId);
        }
        return rounds.stream().map(this::toDetailsDto).toList();
    }

    public RoundResultDetailsDto toDetailsDto(RoundResult round) {
        List<RoundResultDetailsDto.PlayerResultDto> players = playerRoundResultRepository
                .findAllByRoundResult_Id(round.getId()).stream()
                .map(result -> new RoundResultDetailsDto.PlayerResultDto(
                        participantRepository.findById(result.getRequestParticipantId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                        "Request participant not found")).getUserId(),
                        result.getOutcome(), result.getRatingChange()))
                .sorted(Comparator.comparing(RoundResultDetailsDto.PlayerResultDto::userId))
                .toList();
        return new RoundResultDetailsDto(
                round.getId(), round.getActivityRequestId(), round.getRoundNumber(),
                requestRepository.findById(round.getActivityRequestId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Activity request not found")).getSportId(),
                round.getStatus(), round.getCreatedAt(), players);
    }

    @Transactional(readOnly = true)
    public List<PlayerRoundHistoryDto> getPlayerMatches(
            UUID userId, String sportId, int page, int cntPerPage) {
        if (!participantRepository.existsByUserId(userId)) {
            throw new ResourceNotFoundException("Player not found");
        }
        return getPlayerHistory(userId, sportId, page, cntPerPage);
    }

    @Transactional(readOnly = true)
    public Optional<LastGameDto> getLastGame(UUID userId) {
        List<PlayerHistoryRow> history = playerRoundResultRepository.findHistory(
                userId, null, 1, 0);
        if (history.isEmpty()) {
            return Optional.empty();
        }

        PlayerHistoryRow last = history.getFirst();
        List<UUID> playerIds = playerRoundResultRepository
                .findAllByRoundResult_Id(last.roundResultId()).stream()
                .map(result -> participantRepository.findById(result.getRequestParticipantId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Request participant not found")).getUserId())
                .sorted()
                .toList();
        return Optional.of(new LastGameDto(
                last.roundResultId(), last.activityRequestId(), last.roundNumber(),
                last.sportId(), GameOutcome.valueOf(last.outcome()), last.createdAt(),
                playerIds
        ));
    }

    @Transactional(readOnly = true)
    public List<PlayerRoundHistoryDto> getPlayerHistory(
            UUID userId, String sportId, int page, int cntPerPage) {
        if (page < 1) {
            throw new IllegalArgumentException("Page must be at least 1");
        }
        if (cntPerPage < 1 || cntPerPage > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Count per page must be between 1 and " + MAX_PAGE_SIZE);
        }
        // an empty filter (?sportId=) means all sports, like a missing one
        String sportFilter = sportId == null || sportId.isBlank() ? null : sportId;
        long offset = (long) (page - 1) * cntPerPage;
        List<PlayerHistoryRow> rows = playerRoundResultRepository.findHistory(
                userId, sportFilter, cntPerPage, offset);
        return rows.stream().map(row ->
                new PlayerRoundHistoryDto(
                        row.roundResultId(), row.activityRequestId(), row.roundNumber(),
                        row.sportId(), GameOutcome.valueOf(row.outcome()),
                        row.ratingChange(), row.createdAt())).toList();
    }

}
