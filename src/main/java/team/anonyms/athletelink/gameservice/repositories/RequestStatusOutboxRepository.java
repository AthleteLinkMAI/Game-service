package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import team.anonyms.athletelink.gameservice.entities.RequestStatusOutbox;

import java.util.List;
import java.util.UUID;

public interface RequestStatusOutboxRepository extends JpaRepository<RequestStatusOutbox, UUID> {
    boolean existsByRequestId(UUID requestId);

    @Query(value = "SELECT * FROM request_status_outbox WHERE published_at IS NULL "
            + "ORDER BY event_id LIMIT 100 FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<RequestStatusOutbox> findPendingForUpdate();
}
