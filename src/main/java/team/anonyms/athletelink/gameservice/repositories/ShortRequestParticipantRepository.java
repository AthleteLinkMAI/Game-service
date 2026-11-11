package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShortRequestParticipantRepository extends JpaRepository<ShortRequestParticipant, UUID> {
    Optional<ShortRequestParticipant> findByActivityRequestIdAndUserId(UUID activityRequestId, UUID userId);
    List<ShortRequestParticipant> findAllByActivityRequestId(UUID activityRequestId);
    boolean existsByUserId(UUID userId);
}
