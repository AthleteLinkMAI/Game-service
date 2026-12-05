package team.anonyms.athletelink.gameservice.repositories;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.LeaderboardRow;
import team.anonyms.athletelink.gameservice.dto.PlayerHistoryRow;
import team.anonyms.athletelink.gameservice.dto.PlayerTotalsRow;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.PlayerSportStats;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.ParticipantRole;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs against a disposable PostgreSQL database when GAME_PROJECTION_TEST_URL is set. */
@EnabledIfEnvironmentVariable(named = "GAME_PROJECTION_TEST_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=${GAME_PROJECTION_TEST_URL}",
        "spring.datasource.username=${GAME_PROJECTION_TEST_USER:postgres}",
        "spring.datasource.password=${GAME_PROJECTION_TEST_PASSWORD:}",
        "spring.kafka.listener.auto-startup=false",
        "spring.kafka.admin.auto-create=false"
})
@Transactional
class RecordProjectionIntegrationTest {

    @Autowired private EntityManager entityManager;
    @Autowired private ShortActivityRequestRepository requestRepository;
    @Autowired private ShortRequestParticipantRepository participantRepository;
    @Autowired private PlayerSportStatsRepository playerSportStatsRepository;
    @Autowired private PlayerRoundResultRepository playerRoundResultRepository;
    @Autowired private RoundResultRepository roundResultRepository;

    @Test
    void nativeQueriesConstructAllThreeRecords() {
        UUID playerId = UUID.randomUUID();
        UUID opponentId = UUID.randomUUID();
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("Шахматы")
                .wins(3).losses(1).draws(1).score(2200).build());
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("Футбол")
                .wins(1).losses(2).draws(0).score(1800).build());
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(opponentId).sportId("Шахматы")
                .wins(1).losses(3).draws(0).score(1800).build());

        UUID requestId = UUID.randomUUID();
        requestRepository.save(ShortActivityRequest.builder().activityRequestId(requestId)
                .sportId("Шахматы").numberOfRounds(3).organizerId(playerId).build());
        UUID participantId = UUID.randomUUID();
        participantRepository.save(ShortRequestParticipant.builder()
                .requestParticipantId(participantId).activityRequestId(requestId)
                .userId(playerId).role(ParticipantRole.ORGANIZER).build());
        RoundResult round = roundResultRepository.save(RoundResult.builder()
                .activityRequestId(requestId).roundNumber(2)
                .status(GameResultStatus.CONFIRMED)
                .build());
        playerRoundResultRepository.save(PlayerRoundResult.builder()
                .roundResult(round).requestParticipantId(participantId)
                .outcome(GameOutcome.WIN).ratingChange(25).build());
        entityManager.flush();
        entityManager.clear();

        PlayerTotalsRow totals = playerSportStatsRepository.findTotalsByUserId(playerId);
        assertEquals(new PlayerTotalsRow(4L, 3L, 1L, 2L), totals);

        List<LeaderboardRow> leaderboard = playerSportStatsRepository.findLeaderboard(
                "Шахматы", 10, 0);
        assertEquals(2, leaderboard.size());
        assertEquals(playerId, leaderboard.getFirst().userId());
        assertEquals(2200, leaderboard.getFirst().score());
        assertEquals(1L, leaderboard.getFirst().place());
        List<LeaderboardRow> secondPage = playerSportStatsRepository.findLeaderboard("Шахматы", 1, 1);
        assertEquals(opponentId, secondPage.getFirst().userId());
        assertEquals(2L, secondPage.getFirst().place());

        List<PlayerHistoryRow> history = playerRoundResultRepository.findHistory(
                playerId, null, 10, 0);
        assertEquals(1, history.size());
        assertEquals(requestId, history.getFirst().activityRequestId());
        assertEquals(2, history.getFirst().roundNumber());
        assertEquals("WIN", history.getFirst().outcome());
        assertEquals("Шахматы", history.getFirst().sportId());
        assertNotNull(history.getFirst().createdAt());
        assertEquals(1, playerRoundResultRepository.findHistory(playerId, "Шахматы", 10, 0).size());
        assertTrue(playerRoundResultRepository.findHistory(playerId, "Футбол", 10, 0).isEmpty());
    }

    @Test
    void sportStatisticsAreOrderedByScoreWinsAndSportId() {
        UUID playerId = UUID.randomUUID();
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("13").score(2000).wins(1).build());
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("12").score(1800).wins(3).build());
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("11").score(1800).wins(3).build());
        playerSportStatsRepository.save(PlayerSportStats.builder()
                .userId(playerId).sportId("10").score(1800).wins(2).build());
        entityManager.flush();
        entityManager.clear();

        List<String> sportIds = playerSportStatsRepository
                .findOrderedByUserId(playerId)
                .stream().map(PlayerSportStats::getSportId).toList();
        assertEquals(List.of("13", "11", "12", "10"), sportIds);
    }
}
