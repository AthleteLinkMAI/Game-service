package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import team.anonyms.athletelink.gameservice.entities.Vote;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<Vote, UUID> {
    Optional<Vote> findByActivityRequestIdAndRoundNumberAndVoterId(UUID activityRequestId, int roundNumber, UUID voterId);
    List<Vote> findAllByActivityRequestIdAndRoundNumber(UUID activityRequestId, int roundNumber);
    List<Vote> findAllByActivityRequestIdOrderByRoundNumberAscIdAsc(UUID activityRequestId);
}
