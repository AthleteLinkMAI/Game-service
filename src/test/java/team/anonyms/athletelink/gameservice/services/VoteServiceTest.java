package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.entities.Vote;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.PlayerSportStatsRepository;
import team.anonyms.athletelink.gameservice.repositories.RequestStatusOutboxRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;
import team.anonyms.athletelink.gameservice.repositories.VoteRepository;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {
    @Mock VoteRepository voteRepository;
    @Mock ShortActivityRequestRepository requestRepository;
    @Mock ShortRequestParticipantRepository participantRepository;
    @Mock RoundResultRepository roundResultRepository;
    @Mock PlayerRoundResultRepository playerRoundResultRepository;
    @Mock PlayerSportStatsRepository statsRepository;
    @Mock RequestStatusOutboxRepository outboxRepository;
    VoteService service;

    @BeforeEach
    void setUp() {
        service = new VoteService(voteRepository, requestRepository, participantRepository,
                roundResultRepository, playerRoundResultRepository, statsRepository, outboxRepository);
    }

    @Test
    void voteUsesParticipantIdResolvedFromHeaderUserId() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, participantId, roundId);
        when(playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(roundId, participantId))
                .thenReturn(true);
        when(playerRoundResultRepository.findAllByRoundResult_Id(roundId))
                .thenReturn(java.util.List.of(PlayerRoundResult.builder()
                        .requestParticipantId(participantId).build()));

        service.castVote(userId, new VoteToCreateDto(requestId, 1, true));

        ArgumentCaptor<Vote> captor = ArgumentCaptor.forClass(Vote.class);
        verify(voteRepository).saveAndFlush(captor.capture());
        assertEquals(participantId, captor.getValue().getVoterId());
        assertTrue(captor.getValue().isAgreed());
    }

    @Test
    void requestParticipantWhoDidNotPlayThisRoundCannotVote() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, UUID.randomUUID(), roundId);

        assertThrows(ForbiddenException.class,
                () -> service.castVote(userId, new VoteToCreateDto(requestId, 1, true)));
        verify(voteRepository, never()).saveAndFlush(any());
    }

    @Test
    void conflictingSecondVoteIsRejected() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, participantId, roundId);
        when(playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(roundId, participantId))
                .thenReturn(true);
        when(voteRepository.findByActivityRequestIdAndRoundNumberAndVoterId(requestId, 1, participantId))
                .thenReturn(Optional.of(Vote.builder().isAgreed(true).build()));

        assertThrows(ConflictException.class,
                () -> service.castVote(userId, new VoteToCreateDto(requestId, 1, false)));
        verify(voteRepository, never()).saveAndFlush(any());
    }

    private void prepareRound(UUID requestId, UUID userId, UUID participantId, UUID roundId) {
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(
                ShortActivityRequest.builder().activityRequestId(requestId)
                        .numberOfRounds(3).build()));
        when(participantRepository.findByActivityRequestIdAndUserId(requestId, userId))
                .thenReturn(Optional.of(ShortRequestParticipant.builder()
                        .requestParticipantId(participantId).userId(userId)
                        .activityRequestId(requestId).build()));
        when(roundResultRepository.findByActivityRequestIdAndRoundNumber(requestId, 1))
                .thenReturn(Optional.of(RoundResult.builder().id(roundId)
                        .status(GameResultStatus.PENDING).build()));
    }
}
