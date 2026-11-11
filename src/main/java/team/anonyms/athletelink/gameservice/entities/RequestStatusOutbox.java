package team.anonyms.athletelink.gameservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Table(name = "request_status_outbox")
public class RequestStatusOutbox {
    @Id
    private UUID eventId;
    private UUID requestId;
    @Enumerated(EnumType.STRING)
    private RequestStatus status;
    private Instant publishedAt;
}
