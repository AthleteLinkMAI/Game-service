package team.anonyms.athletelink.gameservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Table(name = "short_activity_request")
public class ShortActivityRequest {
    @Id
    private UUID activityRequestId;
    private String sportId;
    private int numberOfRounds;
    private UUID organizerId;
}
