package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.anonyms.athletelink.gameservice.entities.RoundResult;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoundResultRepository extends JpaRepository<RoundResult, UUID> {

    Optional<RoundResult> findByActivityRequestIdAndRoundNumber(UUID activityRequestId, int roundNumber);

    List<RoundResult> findAllByActivityRequestIdOrderByRoundNumberAsc(UUID activityRequestId);

    List<RoundResult> findAllByStatusOrderByCreatedAtAsc(GameResultStatus status);

    // Reads only the request ID, so the round itself is loaded after the request lock is taken
    @Query("SELECT round.activityRequestId FROM RoundResult round WHERE round.id = :roundId")
    Optional<UUID> findActivityRequestIdById(@Param("roundId") UUID roundId);
}
