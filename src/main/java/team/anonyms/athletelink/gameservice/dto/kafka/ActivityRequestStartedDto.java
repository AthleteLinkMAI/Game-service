package team.anonyms.athletelink.gameservice.dto.kafka;

import team.anonyms.athletelink.gameservice.enums.ParticipantRole;

import java.util.List;
import java.util.UUID;

public record ActivityRequestStartedDto(
        String type,
        UUID eventId,
        UUID requestId,
        String sportId,
        int numberOfRounds,
        UUID organizerId,
        List<Participant> participants
) {
    public static final String TYPE = "ACTIVITY_REQUEST_STARTED";

    public record Participant(UUID participantId, UUID userId, ParticipantRole role) {
    }
}
