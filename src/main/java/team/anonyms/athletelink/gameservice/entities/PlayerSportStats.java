package team.anonyms.athletelink.gameservice.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Table(
        name = "player_sport_stats",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_player_sport_stats_user_sport",
                columnNames = {"user_id", "sport_id"}
        )
)
public class PlayerSportStats {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    private UUID userId;

    @NotNull(message = "Sport ID is required")
    private String sportId;

    @NotNull
    @Builder.Default
    private Integer wins = 0;

    @NotNull
    @Builder.Default
    private Integer losses = 0;

    @NotNull
    @Builder.Default
    private Integer draws = 0;

    @NotNull
    @Builder.Default
    private Integer score = 0;
}
