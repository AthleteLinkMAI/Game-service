package team.anonyms.athletelink.gameservice.dto;

import jakarta.validation.constraints.NotNull;

/** Admin decision on a disputed round: confirm the recorded result or annul it. */
public record RoundResolutionDto(
        @NotNull Boolean confirmed
) {
}
