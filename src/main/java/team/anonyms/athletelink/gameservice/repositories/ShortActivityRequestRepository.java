package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;

import java.util.Optional;
import java.util.UUID;

public interface ShortActivityRequestRepository extends JpaRepository<ShortActivityRequest, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT request FROM ShortActivityRequest request WHERE request.activityRequestId = :requestId")
    Optional<ShortActivityRequest> findByIdForUpdate(@Param("requestId") UUID requestId);
}
