package team.anonyms.athletelink.gameservice.dto;

import java.util.List;
import java.util.UUID;

/** A round whose voting ended in a conflict, with everything an admin needs to resolve it. */
public record DisputedRoundDto(
        RoundResultDetailsDto round,
        UUID organizerId,
        List<VoteDto> votes
) {
}
