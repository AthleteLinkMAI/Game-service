package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.DisputedRoundDto;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.exceptions.ConflictException;
import team.anonyms.athletelink.gameservice.exceptions.ForbiddenException;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.repositories.PlayerRoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.RoundResultRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.VoteRepository;

import java.util.List;
import java.util.UUID;

/** Admin handling of rounds whose voting ended in a conflict. */
@Service
@RequiredArgsConstructor
public class DisputeService {
    private static final String ADMIN_ROLE = "ADMIN";

    private final RoundResultRepository roundResultRepository;
    private final PlayerRoundResultRepository playerRoundResultRepository;
    private final VoteRepository voteRepository;
    private final ShortActivityRequestRepository requestRepository;
    private final RoundResultService roundResultService;
    private final VoteService voteService;

    @Transactional(readOnly = true)
    public List<DisputedRoundDto> getDisputedRounds(String role) {
        requireAdmin(role);
        return roundResultRepository.findAllByStatusOrderByCreatedAtAsc(GameResultStatus.DISPUTED).stream()
                .map(round -> new DisputedRoundDto(
                        roundResultService.toDetailsDto(round),
                        requestRepository.findById(round.getActivityRequestId())
                                .map(ShortActivityRequest::getOrganizerId)
                                .orElse(null),
                        voteService.toVoteDtos(round.getActivityRequestId(),
                                voteRepository.findAllByActivityRequestIdAndRoundNumber(
                                        round.getActivityRequestId(), round.getRoundNumber()))))
                .toList();
    }

    /**
     * Confirming applies the recorded result as if the players had agreed; annulling removes
     * the round together with its votes, so the organizer can submit it again.
     */
    @Transactional
    public void resolve(String role, UUID roundId, boolean confirmed) {
        requireAdmin(role);
        UUID requestId = roundResultRepository.findActivityRequestIdById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round result not found"));
        // Same lock as voting: two decisions on one request cannot interleave
        ShortActivityRequest request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity request not found"));
        RoundResult round = roundResultRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round result not found"));
        if (request.getStatus() != RequestStatus.ACTIVE) {
            throw new ConflictException("The game is already finished");
        }
        if (round.getStatus() != GameResultStatus.DISPUTED) {
            throw new ConflictException("Only a disputed round can be resolved");
        }

        if (confirmed) {
            voteService.confirmRound(request, round,
                    playerRoundResultRepository.findAllByRoundResult_Id(roundId));
            return;
        }
        voteService.discardRound(round);
    }

    private void requireAdmin(String role) {
        if (!ADMIN_ROLE.equals(role)) {
            throw new ForbiddenException("Only an admin can handle disputed rounds");
        }
    }
}
