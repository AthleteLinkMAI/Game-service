package team.anonyms.athletelink.gameservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record VoteToCreateDto(
        @NotNull UUID activityRequestId,
        @NotNull @Min(1) Integer roundNumber,
        @NotNull Boolean is_agreed
) {
}
