package team.anonyms.athletelink.gameservice.dto;

import java.util.UUID;

public record VoteDto(
        UUID id,
        UUID activityRequestId,
        Integer roundNumber,
        UUID voterId,
        Boolean is_agreed
) {
}
