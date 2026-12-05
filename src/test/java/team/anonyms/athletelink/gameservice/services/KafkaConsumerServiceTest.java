package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.dto.kafka.ActivityRequestStartedDto;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class KafkaConsumerServiceTest {
    @Mock RequestSnapshotService requestSnapshotService;

    @Test
    void startedRequestEventPassesBothParticipantAndUserIdsToSnapshotService() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID participantId = UUID.randomUUID();
        String json = """
                {"type":"ACTIVITY_REQUEST_STARTED","eventId":"%s","requestId":"%s",
                 "sportId":"Шахматы","numberOfRounds":3,"organizerId":"%s",
                 "participants":[{"participantId":"%s","userId":"%s","role":"ORGANIZER"}]}
                """.formatted(UUID.randomUUID(), requestId, organizerId, participantId, organizerId);

        new KafkaConsumerService(new ObjectMapper(), requestSnapshotService)
                .receiveActivityRequestChange(json);

        ArgumentCaptor<ActivityRequestStartedDto> captor = ArgumentCaptor.forClass(ActivityRequestStartedDto.class);
        verify(requestSnapshotService).recordStartedRequest(captor.capture());
        assertEquals(requestId, captor.getValue().requestId());
        assertEquals("Шахматы", captor.getValue().sportId());
        assertEquals(participantId, captor.getValue().participants().getFirst().participantId());
        assertEquals(organizerId, captor.getValue().participants().getFirst().userId());
    }

    @Test
    void unrelatedEventIsIgnored() {
        new KafkaConsumerService(new ObjectMapper(), requestSnapshotService)
                .receiveActivityRequestChange("{\"type\":\"OTHER_EVENT\"}");
        verify(requestSnapshotService, never()).recordStartedRequest(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void invalidJsonIsRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                new KafkaConsumerService(new ObjectMapper(), requestSnapshotService)
                        .receiveActivityRequestChange("{broken"));
    }
}
