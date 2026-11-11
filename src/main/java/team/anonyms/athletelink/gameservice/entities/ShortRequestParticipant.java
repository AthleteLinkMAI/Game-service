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
import team.anonyms.athletelink.gameservice.enums.ParticipantRole;

import java.util.UUID;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Table(name = "short_request_participant")
public class ShortRequestParticipant {
    @Id
    private UUID requestParticipantId;
    private UUID activityRequestId;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private ParticipantRole role;
}
