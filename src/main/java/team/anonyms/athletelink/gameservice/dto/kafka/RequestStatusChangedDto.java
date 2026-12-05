package team.anonyms.athletelink.gameservice.dto.kafka;

import team.anonyms.athletelink.gameservice.enums.RequestStatus;

import java.util.UUID;

public record RequestStatusChangedDto(
        String type,
        UUID eventId,
        UUID requestId,
        RequestStatus status
) {
    public static final String TYPE = "REQUEST_STATUS_CHANGED";

    public RequestStatusChangedDto(UUID eventId, UUID requestId, RequestStatus status) {
        this(TYPE, eventId, requestId, status);
    }
}
