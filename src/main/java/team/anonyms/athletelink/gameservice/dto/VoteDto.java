package team.anonyms.athletelink.gameservice.dto;

import java.util.UUID;

public record VoteDto(
        UUID id,
        UUID activityRequestId,
        Integer roundNumber,
        UUID voterId, // user ID of the voter (votes themselves are stored per request participant)
        Boolean is_agreed
) {
}
