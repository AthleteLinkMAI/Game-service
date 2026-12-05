package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.entities.PlayerRoundResult;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.VoteRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DisputeServiceTest {
    @Mock RoundResultRepository roundResultRepository;
    @Mock PlayerRoundResultRepository playerRoundResultRepository;
    @Mock VoteRepository voteRepository;
    @Mock ShortActivityRequestRepository requestRepository;
    @Mock RoundResultService roundResultService;
    @Mock VoteService voteService;
    DisputeService service;

    @BeforeEach
    void setUp() {
        service = new DisputeService(roundResultRepository, playerRoundResultRepository, voteRepository,
                requestRepository, roundResultService, voteService);
    }

    @Test
    void onlyAdminCanHandleDisputes() {
        assertThrows(ForbiddenException.class, () -> service.getDisputedRounds("USER"));
        assertThrows(ForbiddenException.class, () -> service.resolve("MODERATOR", UUID.randomUUID(), true));
        verifyNoInteractions(roundResultRepository, voteService);
    }

    @Test
    void confirmingAppliesTheRecordedResult() {
        RoundResult round = disputedRound();
        ShortActivityRequest request = stubLockedRound(round);
        List<PlayerRoundResult> players = List.of(PlayerRoundResult.builder().build());
        when(playerRoundResultRepository.findAllByRoundResult_Id(round.getId())).thenReturn(players);

        service.resolve("ADMIN", round.getId(), true);

        verify(voteService).confirmRound(request, round, players);
        verify(roundResultRepository, never()).delete(any());
    }

    @Test
    void annullingRemovesTheRoundWithItsVotesSoItCanBeSubmittedAgain() {
        RoundResult round = disputedRound();
        stubLockedRound(round);

        service.resolve("ADMIN", round.getId(), false);

        verify(voteService).discardRound(round);
        verify(voteService, never()).confirmRound(any(), any(), any());
    }

    @Test
    void roundThatIsNotDisputedCannotBeResolved() {
        RoundResult round = disputedRound();
        round.setStatus(GameResultStatus.PENDING);
        stubLockedRound(round);

        assertThrows(ConflictException.class, () -> service.resolve("ADMIN", round.getId(), true));
        verify(voteService, never()).confirmRound(any(), any(), any());
    }

    private RoundResult disputedRound() {
        return RoundResult.builder().id(UUID.randomUUID()).activityRequestId(UUID.randomUUID())
                .roundNumber(2).status(GameResultStatus.DISPUTED).build();
    }

    private ShortActivityRequest stubLockedRound(RoundResult round) {
        ShortActivityRequest request = ShortActivityRequest.builder()
                .activityRequestId(round.getActivityRequestId()).build();
        when(roundResultRepository.findActivityRequestIdById(round.getId()))
                .thenReturn(Optional.of(round.getActivityRequestId()));
        when(requestRepository.findByIdForUpdate(round.getActivityRequestId())).thenReturn(Optional.of(request));
        when(roundResultRepository.findById(round.getId())).thenReturn(Optional.of(round));
        return request;
    }
}
