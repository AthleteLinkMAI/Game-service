package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.dto.CreateRoundResultDto;
import team.anonyms.athletelink.gameservice.dto.PlayerHistoryRow;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoundResultServiceTest {
    @Mock RoundResultRepository roundResultRepository;
    @Mock PlayerRoundResultRepository playerRoundResultRepository;
    @Mock ShortActivityRequestRepository requestRepository;
    @Mock ShortRequestParticipantRepository participantRepository;

    private RoundResultService service;

    @BeforeEach
    void setUp() {
        service = new RoundResultService(roundResultRepository, playerRoundResultRepository,
                requestRepository, participantRepository);
    }

    @Test
    void organizerCreatesPendingRoundWithoutRatingChanges() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        CreateRoundResultDto dto = result(requestId, playerId);
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(request(requestId, organizerId)));
        when(participantRepository.findByActivityRequestIdAndUserId(requestId, playerId))
                .thenReturn(Optional.of(participant(requestId, playerId)));
        when(roundResultRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            RoundResult round = invocation.getArgument(0);
            round.setId(roundId);
            round.setCreatedAt(Instant.parse("2026-11-11T12:00:00Z"));
            return round;
        });
        when(playerRoundResultRepository.findAllByRoundResult_Id(roundId)).thenReturn(List.of());

        var response = service.createRoundResult(organizerId, dto);

        assertEquals(GameResultStatus.PENDING, response.status());
        assertEquals(0, response.players().size());
        assertEquals("Шахматы", response.sportId());
        ArgumentCaptor<PlayerRoundResult> playerResult = ArgumentCaptor.forClass(PlayerRoundResult.class);
        verify(playerRoundResultRepository).save(playerResult.capture());
        assertEquals(0, playerResult.getValue().getRatingChange());
        assertNotNull(playerResult.getValue().getRequestParticipantId());
    }

    @Test
    void nonOrganizerCannotSubmitResult() {
        UUID requestId = UUID.randomUUID();
        when(requestRepository.findById(requestId))
                .thenReturn(Optional.of(request(requestId, UUID.randomUUID())));
        assertThrows(ForbiddenException.class,
                () -> service.createRoundResult(UUID.randomUUID(), result(requestId, UUID.randomUUID())));
        verify(roundResultRepository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateRoundCannotBeSubmittedAgain() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        when(requestRepository.findById(requestId))
                .thenReturn(Optional.of(request(requestId, organizerId)));
        when(roundResultRepository.findByActivityRequestIdAndRoundNumber(requestId, 1))
                .thenReturn(Optional.of(RoundResult.builder().id(UUID.randomUUID()).build()));
        assertThrows(ConflictException.class,
                () -> service.createRoundResult(organizerId, result(requestId, UUID.randomUUID())));
        verify(playerRoundResultRepository, never()).save(any());
    }

    @Test
    void finishedGameAcceptsNoResults() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        ShortActivityRequest finished = request(requestId, organizerId);
        finished.setStatus(RequestStatus.COMPLETED);
        when(requestRepository.findById(requestId)).thenReturn(Optional.of(finished));

        assertThrows(ConflictException.class,
                () -> service.createRoundResult(organizerId, result(requestId, UUID.randomUUID())));
        verify(roundResultRepository, never()).saveAndFlush(any());
    }

    @Test
    void historyUsesRequestedPageAndSport() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        PlayerHistoryRow row = new PlayerHistoryRow(UUID.randomUUID(), requestId, 2,
                "Шахматы", "WIN", 0, Instant.parse("2026-11-11T12:00:00Z"));
        when(participantRepository.existsByUserId(userId)).thenReturn(true);
        when(playerRoundResultRepository.findHistory(userId, "Шахматы", 1, 1L))
                .thenReturn(List.of(row));

        var response = service.getPlayerMatches(userId, "Шахматы", 2, 1);

        assertEquals(1, response.size());
        assertEquals(requestId, response.getFirst().activityRequestId());
        assertEquals("Шахматы", response.getFirst().sportId());
        verify(playerRoundResultRepository).findHistory(userId, "Шахматы", 1, 1L);
    }

    @Test
    void emptySportFilterReadsAllSports() {
        UUID userId = UUID.randomUUID();
        when(participantRepository.existsByUserId(userId)).thenReturn(true);

        assertTrue(service.getPlayerMatches(userId, "", 1, 20).isEmpty());
        verify(playerRoundResultRepository).findHistory(userId, null, 20, 0L);
    }

    @Test
    void historyRejectsInvalidPage() {
        assertThrows(IllegalArgumentException.class,
                () -> service.getPlayerHistory(UUID.randomUUID(), null, 0, 20));
        verifyNoInteractions(playerRoundResultRepository);
    }

    private ShortActivityRequest request(UUID requestId, UUID organizerId) {
        return ShortActivityRequest.builder().activityRequestId(requestId)
                .organizerId(organizerId).sportId("Шахматы").numberOfRounds(3).build();
    }

    private ShortRequestParticipant participant(UUID requestId, UUID userId) {
        return ShortRequestParticipant.builder().requestParticipantId(UUID.randomUUID())
                .activityRequestId(requestId).userId(userId).build();
    }

    private CreateRoundResultDto result(UUID requestId, UUID userId) {
        return new CreateRoundResultDto(requestId, 1,
                List.of(new CreateRoundResultDto.PlayerResultEntry(userId, GameOutcome.WIN)));
    }
}
