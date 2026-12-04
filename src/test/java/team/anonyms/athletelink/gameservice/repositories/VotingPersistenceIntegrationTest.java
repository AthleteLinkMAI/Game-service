package team.anonyms.athletelink.gameservice.repositories;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.CreateRoundResultDto;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;
import team.anonyms.athletelink.gameservice.dto.kafka.ActivityRequestStartedDto;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.ParticipantRole;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.services.RequestSnapshotService;
import team.anonyms.athletelink.gameservice.services.RoundResultService;
import team.anonyms.athletelink.gameservice.services.VoteService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "GAME_PROJECTION_TEST_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=${GAME_PROJECTION_TEST_URL}",
        "spring.datasource.username=${GAME_PROJECTION_TEST_USER:postgres}",
        "spring.datasource.password=${GAME_PROJECTION_TEST_PASSWORD:}",
        "spring.kafka.listener.auto-startup=false",
        "spring.kafka.admin.auto-create=false"
})
@Transactional
class VotingPersistenceIntegrationTest {
    @Autowired RequestSnapshotService requestSnapshotService;
    @Autowired RoundResultService roundResultService;
    @Autowired VoteService voteService;
    @Autowired VoteRepository voteRepository;
    @Autowired PlayerRoundResultRepository playerRoundResultRepository;
    @Autowired PlayerSportStatsRepository statsRepository;
    @Autowired RequestStatusOutboxRepository outboxRepository;
    @Autowired ShortActivityRequestRepository requestRepository;

    @Test
    void startedRequestRoundAndVoteKeepUserAndParticipantIdsLinked() {
        UUID requestId = UUID.randomUUID();
        UUID organizerUserId = UUID.randomUUID();
        UUID organizerParticipantId = UUID.randomUUID();
        UUID playerUserId = UUID.randomUUID();
        UUID playerParticipantId = UUID.randomUUID();

        requestSnapshotService.recordStartedRequest(new ActivityRequestStartedDto(
                ActivityRequestStartedDto.TYPE, UUID.randomUUID(), requestId, "7", 2,
                organizerUserId, List.of(
                        new ActivityRequestStartedDto.Participant(
                                organizerParticipantId, organizerUserId, ParticipantRole.ORGANIZER),
                        new ActivityRequestStartedDto.Participant(
                                playerParticipantId, playerUserId, ParticipantRole.PLAYER))));

        var result = roundResultService.createRoundResult(organizerUserId,
                new CreateRoundResultDto(requestId, 1, List.of(
                        new CreateRoundResultDto.PlayerResultEntry(organizerUserId, GameOutcome.WIN),
                        new CreateRoundResultDto.PlayerResultEntry(playerUserId, GameOutcome.LOSS))));
        assertEquals(GameResultStatus.PENDING, result.status());
        assertEquals(2, result.players().size());
        assertTrue(result.players().stream().allMatch(player -> player.ratingChange() == 0));

        voteService.castVote(playerUserId, new VoteToCreateDto(requestId, 1, true));

        var votes = voteService.getVotes(playerUserId, requestId);
        assertEquals(1, votes.size());
        // stored per participant, exposed as the user ID
        assertEquals(playerUserId, votes.getFirst().voterId());
        assertTrue(voteRepository.findByActivityRequestIdAndRoundNumberAndVoterId(
                requestId, 1, playerParticipantId).isPresent());
        assertEquals(GameResultStatus.PENDING,
                roundResultService.getRoundResultsByActivityRequestId(requestId).getFirst().status());

        // 2:0 is a clear majority; a margin of one vote or less would be a conflict
        voteService.castVote(organizerUserId, new VoteToCreateDto(requestId, 1, true));
        var confirmed = roundResultService.getRoundResultsByActivityRequestId(requestId).getFirst();
        assertEquals(GameResultStatus.CONFIRMED, confirmed.status());
        assertEquals(50, confirmed.players().stream()
                .filter(entry -> entry.userId().equals(organizerUserId))
                .findFirst().orElseThrow().ratingChange());
        assertEquals(-50, confirmed.players().stream()
                .filter(entry -> entry.userId().equals(playerUserId))
                .findFirst().orElseThrow().ratingChange());
        assertEquals(1, statsRepository.findByUserIdAndSportId(organizerUserId, "7")
                .orElseThrow().getWins());
        assertFalse(outboxRepository.existsByRequestId(requestId));
        assertEquals(1, playerRoundResultRepository.findHistory(organizerUserId, null, 10, 0).size());
    }

    @Test
    void oneVoteMajorityAgainstDisputesRoundWithoutChangingStatistics() {
        UUID requestId = UUID.randomUUID();
        UUID organizer = UUID.randomUUID();
        UUID player1 = UUID.randomUUID();
        UUID player2 = UUID.randomUUID();
        requestSnapshotService.recordStartedRequest(new ActivityRequestStartedDto(
                ActivityRequestStartedDto.TYPE, UUID.randomUUID(), requestId, "7", 1,
                organizer, List.of(
                        participant(organizer, ParticipantRole.ORGANIZER),
                        participant(player1, ParticipantRole.PLAYER),
                        participant(player2, ParticipantRole.PLAYER))));
        roundResultService.createRoundResult(organizer, new CreateRoundResultDto(requestId, 1,
                List.of(player(organizer, GameOutcome.WIN),
                        player(player1, GameOutcome.LOSS),
                        player(player2, GameOutcome.LOSS))));

        voteService.castVote(organizer, new VoteToCreateDto(requestId, 1, true));
        voteService.castVote(player1, new VoteToCreateDto(requestId, 1, false));
        assertEquals(GameResultStatus.PENDING,
                roundResultService.getRoundResultsByActivityRequestId(requestId).getFirst().status());
        voteService.castVote(player2, new VoteToCreateDto(requestId, 1, false));

        var disputed = roundResultService.getRoundResultsByActivityRequestId(requestId).getFirst();
        assertEquals(GameResultStatus.DISPUTED, disputed.status());
        assertTrue(disputed.players().stream().allMatch(entry -> entry.ratingChange() == 0));
        assertTrue(statsRepository.findByUserIdAndSportId(organizer, "7").isEmpty());
        assertTrue(playerRoundResultRepository.findHistory(organizer, null, 10, 0).isEmpty());
        assertFalse(outboxRepository.existsByRequestId(requestId));
    }

    @Test
    void finalConfirmedRoundCreatesOneCompletionEvent() {
        UUID requestId = UUID.randomUUID();
        UUID organizer = UUID.randomUUID();
        UUID player = UUID.randomUUID();
        requestSnapshotService.recordStartedRequest(new ActivityRequestStartedDto(
                ActivityRequestStartedDto.TYPE, UUID.randomUUID(), requestId, "7", 2,
                organizer, List.of(
                        participant(organizer, ParticipantRole.ORGANIZER),
                        participant(player, ParticipantRole.PLAYER))));
        for (int roundNumber = 1; roundNumber <= 2; roundNumber++) {
            roundResultService.createRoundResult(organizer,
                    new CreateRoundResultDto(requestId, roundNumber, List.of(
                            player(organizer, GameOutcome.WIN),
                            player(player, GameOutcome.LOSS))));
            voteService.castVote(organizer, new VoteToCreateDto(requestId, roundNumber, true));
            voteService.castVote(player, new VoteToCreateDto(requestId, roundNumber, true));
        }

        assertTrue(outboxRepository.existsByRequestId(requestId));
        assertEquals(RequestStatus.COMPLETED, requestRepository.findById(requestId).orElseThrow().getStatus());
        assertThrows(ConflictException.class, () -> roundResultService.createRoundResult(organizer,
                new CreateRoundResultDto(requestId, 1, List.of(player(organizer, GameOutcome.WIN)))));
        assertEquals(RequestStatus.COMPLETED,
                outboxRepository.findAll().stream()
                        .filter(event -> event.getRequestId().equals(requestId))
                        .findFirst().orElseThrow().getStatus());
        assertTrue(roundResultService.getRoundResultsByActivityRequestId(requestId).stream()
                .allMatch(round -> round.status() == GameResultStatus.CONFIRMED));
        assertEquals(2, statsRepository.findByUserIdAndSportId(organizer, "7")
                .orElseThrow().getWins());
        assertEquals(2, statsRepository.findByUserIdAndSportId(player, "7")
                .orElseThrow().getLosses());
    }

    @Test
    void clearRejectionDiscardsRoundSoOrganizerSubmitsItAgain() {
        UUID requestId = UUID.randomUUID();
        UUID organizer = UUID.randomUUID();
        UUID player = UUID.randomUUID();
        requestSnapshotService.recordStartedRequest(new ActivityRequestStartedDto(
                ActivityRequestStartedDto.TYPE, UUID.randomUUID(), requestId, "Настольный теннис", 1,
                organizer, List.of(
                        participant(organizer, ParticipantRole.ORGANIZER),
                        participant(player, ParticipantRole.PLAYER))));
        roundResultService.createRoundResult(organizer, new CreateRoundResultDto(requestId, 1,
                List.of(player(organizer, GameOutcome.WIN), player(player, GameOutcome.LOSS))));

        // 0:2 needs no admin: the round is dropped together with its votes
        voteService.castVote(organizer, new VoteToCreateDto(requestId, 1, false));
        voteService.castVote(player, new VoteToCreateDto(requestId, 1, false));
        assertThrows(ResourceNotFoundException.class,
                () -> roundResultService.getRoundResultsByActivityRequestId(requestId));
        assertTrue(voteService.getVotes(player, requestId).isEmpty());
        assertTrue(statsRepository.findByUserIdAndSportId(organizer, "Настольный теннис").isEmpty());

        roundResultService.createRoundResult(organizer, new CreateRoundResultDto(requestId, 1,
                List.of(player(organizer, GameOutcome.LOSS), player(player, GameOutcome.WIN))));
        voteService.castVote(organizer, new VoteToCreateDto(requestId, 1, true));
        voteService.castVote(player, new VoteToCreateDto(requestId, 1, true));
        var confirmed = roundResultService.getRoundResultsByActivityRequestId(requestId).getFirst();
        assertEquals(GameResultStatus.CONFIRMED, confirmed.status());
        assertEquals("Настольный теннис", confirmed.sportId());
        assertEquals(1, statsRepository.findByUserIdAndSportId(player, "Настольный теннис")
                .orElseThrow().getWins());
    }

    private ActivityRequestStartedDto.Participant participant(UUID userId, ParticipantRole role) {
        return new ActivityRequestStartedDto.Participant(UUID.randomUUID(), userId, role);
    }

    private CreateRoundResultDto.PlayerResultEntry player(UUID userId, GameOutcome outcome) {
        return new CreateRoundResultDto.PlayerResultEntry(userId, outcome);
    }
}
