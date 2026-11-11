package team.anonyms.athletelink.gameservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;

import java.util.List;
import java.util.UUID;

public record CreateRoundResultDto(
        @NotNull UUID activityRequestId,
        @NotNull @Min(1) Integer roundNumber,
        @NotEmpty List<@NotNull @Valid PlayerResultEntry> players
) {
    public record PlayerResultEntry(
            @NotNull UUID userId,
            @NotNull GameOutcome outcome
    ) {
    }
}
