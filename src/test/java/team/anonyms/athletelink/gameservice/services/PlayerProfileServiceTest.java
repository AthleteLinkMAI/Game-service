package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.dto.PlayerTotalsRow;
import team.anonyms.athletelink.gameservice.entities.PlayerSportStats;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.repositories.PlayerSportStatsRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerProfileServiceTest {
    @Mock PlayerSportStatsRepository statsRepository;
    @Mock ShortRequestParticipantRepository participantRepository;
    PlayerProfileService service;

    @BeforeEach
    void setUp() {
        service = new PlayerProfileService(statsRepository, participantRepository);
    }

    @Test
    void summaryCountsRoundsAcrossSports() {
        UUID userId = UUID.randomUUID();
        when(participantRepository.existsByUserId(userId)).thenReturn(true);
        when(statsRepository.findTotalsByUserId(userId))
                .thenReturn(new PlayerTotalsRow(7L, 4L, 1L, 2L));
        var response = service.getSummary(userId);
        assertEquals(12, response.summary().roundsPlayed());
        assertEquals(2, response.summary().sportsPlayed());
    }

    @Test
    void sportDetailsUseUserIdAndSportName() {
        UUID userId = UUID.randomUUID();
        when(participantRepository.existsByUserId(userId)).thenReturn(true);
        when(statsRepository.findByUserIdAndSportId(userId, "Шахматы"))
                .thenReturn(Optional.of(stats(userId, "Шахматы", 2200, 5, 2, 1)));
        when(statsRepository.countPlayersAhead("Шахматы", 2200)).thenReturn(6L);
        var response = service.getSportDetails(userId, "Шахматы");
        assertEquals("Шахматы", response.sportId());
        assertEquals(8, response.roundsPlayed());
        assertEquals(7, response.leaderboardPlace());
    }

    @Test
    void bestAndOtherSportsUseOrderedStatistics() {
        UUID userId = UUID.randomUUID();
        when(participantRepository.existsByUserId(userId)).thenReturn(true);
        when(statsRepository.findOrderedByUserId(userId)).thenReturn(List.of(
                stats(userId, "Шахматы", 2200, 3, 1, 1),
                stats(userId, "Футбол", 1900, 2, 1, 0)));
        when(statsRepository.countPlayersAhead("Шахматы", 2200)).thenReturn(6L);
        var best = service.getBestSport(userId).orElseThrow();
        assertEquals("Шахматы", best.sportId());
        assertEquals(60.0, best.winRatePercent());
        assertEquals(7, best.leaderboardPlace());
        assertEquals(List.of("Футбол"), service.getOtherSports(userId).stream()
                .map(sport -> sport.sportId()).toList());
    }

    @Test
    void knownUserWithNoStatsHasNoBestSport() {
        UUID userId = UUID.randomUUID();
        when(participantRepository.existsByUserId(userId)).thenReturn(true);
        when(statsRepository.findOrderedByUserId(userId)).thenReturn(List.of());
        assertTrue(service.getBestSport(userId).isEmpty());
        assertTrue(service.getOtherSports(userId).isEmpty());
    }

    @Test
    void unknownUserIsNotTreatedAsEmptyStatistics() {
        UUID userId = UUID.randomUUID();
        assertThrows(ResourceNotFoundException.class, () -> service.getBestSport(userId));
        assertThrows(ResourceNotFoundException.class, () -> service.getSummary(userId));
        verifyNoInteractions(statsRepository);
    }

    private PlayerSportStats stats(UUID userId, String sportId,
                                   int score, int wins, int losses, int draws) {
        return PlayerSportStats.builder().userId(userId).sportId(sportId)
                .score(score).wins(wins).losses(losses).draws(draws).build();
    }
}
