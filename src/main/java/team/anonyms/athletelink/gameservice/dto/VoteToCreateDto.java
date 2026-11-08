package team.anonyms.athletelink.gameservice.dto;

import java.util.UUID;

public record VoteToCreateDto(
        UUID activityRequestId,
        Integer roundNumber,
        Boolean is_agreed
) {
}
