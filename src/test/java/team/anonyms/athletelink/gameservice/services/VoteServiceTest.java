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
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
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

    @Test
    void oneVoteMarginMakesRoundDisputedWithoutRatingChanges() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        UUID otherParticipantId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, participantId, roundId);
        when(playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(roundId, participantId))
                .thenReturn(true);
        when(playerRoundResultRepository.findAllByRoundResult_Id(roundId)).thenReturn(java.util.List.of(
                PlayerRoundResult.builder().requestParticipantId(participantId).build(),
                PlayerRoundResult.builder().requestParticipantId(otherParticipantId).build()));
        when(voteRepository.findAllByActivityRequestIdAndRoundNumber(requestId, 1)).thenReturn(java.util.List.of(
                Vote.builder().voterId(otherParticipantId).isAgreed(false).build(),
                Vote.builder().voterId(participantId).isAgreed(true).build()));

        service.castVote(userId, new VoteToCreateDto(requestId, 1, true));

        RoundResult round = roundResultRepository.findByActivityRequestIdAndRoundNumber(requestId, 1)
                .orElseThrow();
        assertEquals(GameResultStatus.DISPUTED, round.getStatus());
        verifyNoInteractions(statsRepository);
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void clearRejectionDiscardsRoundSoItIsSubmittedAndVotedAgain() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        UUID otherParticipantId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, participantId, roundId);
        when(playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(roundId, participantId))
                .thenReturn(true);
        var playerResults = java.util.List.of(
                PlayerRoundResult.builder().requestParticipantId(participantId).build(),
                PlayerRoundResult.builder().requestParticipantId(otherParticipantId).build());
        when(playerRoundResultRepository.findAllByRoundResult_Id(roundId)).thenReturn(playerResults);
        var votes = java.util.List.of(
                Vote.builder().voterId(otherParticipantId).isAgreed(false).build(),
                Vote.builder().voterId(participantId).isAgreed(false).build());
        when(voteRepository.findAllByActivityRequestIdAndRoundNumber(requestId, 1)).thenReturn(votes);

        service.castVote(userId, new VoteToCreateDto(requestId, 1, false));

        RoundResult round = roundResultRepository.findByActivityRequestIdAndRoundNumber(requestId, 1)
                .orElseThrow();
        verify(voteRepository).deleteAll(votes);
        verify(playerRoundResultRepository).deleteAll(playerResults);
        verify(roundResultRepository).delete(round);
        assertEquals(GameResultStatus.PENDING, round.getStatus());
        verifyNoInteractions(statsRepository);
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void finishedGameAcceptsNoVotes() {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        prepareRound(requestId, userId, participantId, roundId, RequestStatus.COMPLETED);
        when(playerRoundResultRepository.existsByRoundResult_IdAndRequestParticipantId(roundId, participantId))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.castVote(userId, new VoteToCreateDto(requestId, 1, true)));
        verify(voteRepository, never()).saveAndFlush(any());
    }

    @Test
    void confirmingTheLastRoundCompletesTheGame() {
        UUID requestId = UUID.randomUUID();
        ShortActivityRequest request = ShortActivityRequest.builder().activityRequestId(requestId)
                .sportId("Шахматы").numberOfRounds(1).build();
        RoundResult round = RoundResult.builder().id(UUID.randomUUID()).activityRequestId(requestId)
                .roundNumber(1).status(GameResultStatus.DISPUTED).build();
        when(roundResultRepository.findAllByActivityRequestIdOrderByRoundNumberAsc(requestId))
                .thenReturn(java.util.List.of(round));

        service.confirmRound(request, round, java.util.List.of());

        assertEquals(GameResultStatus.CONFIRMED, round.getStatus());
        assertEquals(RequestStatus.COMPLETED, request.getStatus());
        verify(outboxRepository).save(any());
    }

    private void prepareRound(UUID requestId, UUID userId, UUID participantId, UUID roundId) {
        prepareRound(requestId, userId, participantId, roundId, RequestStatus.ACTIVE);
    }

    private void prepareRound(UUID requestId, UUID userId, UUID participantId, UUID roundId,
                              RequestStatus requestStatus) {
        when(requestRepository.findByIdForUpdate(requestId)).thenReturn(Optional.of(
                ShortActivityRequest.builder().activityRequestId(requestId)
                        .numberOfRounds(3).status(requestStatus).build()));
        when(participantRepository.findByActivityRequestIdAndUserId(requestId, userId))
                .thenReturn(Optional.of(ShortRequestParticipant.builder()
                        .requestParticipantId(participantId).userId(userId)
                        .activityRequestId(requestId).build()));
        when(roundResultRepository.findByActivityRequestIdAndRoundNumber(requestId, 1))
                .thenReturn(Optional.of(RoundResult.builder().id(roundId)
                        .activityRequestId(requestId).roundNumber(1)
                        .status(GameResultStatus.PENDING).build()));
    }
}
