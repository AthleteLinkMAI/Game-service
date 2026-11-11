package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.SendResult;
import team.anonyms.athletelink.gameservice.dto.kafka.RequestStatusChangedDto;
import team.anonyms.athletelink.gameservice.entities.RequestStatusOutbox;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.repositories.RequestStatusOutboxRepository;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RequestStatusOutboxPublisherTest {
    @Mock RequestStatusOutboxRepository repository;
    @Mock KafkaProducerService producer;

    @Test
    void marksEventPublishedOnlyAfterKafkaAcknowledgesIt() {
        RequestStatusOutbox event = RequestStatusOutbox.builder()
                .eventId(UUID.randomUUID()).requestId(UUID.randomUUID())
                .status(RequestStatus.COMPLETED).build();
        when(repository.findPendingForUpdate()).thenReturn(List.of(event));
        when(producer.sendRequestStatusChanged(any()))
                .thenReturn(CompletableFuture.<SendResult<UUID, Object>>completedFuture(null));

        new RequestStatusOutboxPublisher(repository, producer).publishPending();

        ArgumentCaptor<RequestStatusChangedDto> sent = ArgumentCaptor.forClass(RequestStatusChangedDto.class);
        verify(producer).sendRequestStatusChanged(sent.capture());
        assertEquals(event.getEventId(), sent.getValue().eventId());
        assertEquals(event.getRequestId(), sent.getValue().requestId());
        assertEquals(RequestStatus.COMPLETED, sent.getValue().status());
        assertNotNull(event.getPublishedAt());
    }

    @Test
    void failedKafkaSendLeavesEventPendingForRetry() {
        RequestStatusOutbox event = RequestStatusOutbox.builder()
                .eventId(UUID.randomUUID()).requestId(UUID.randomUUID())
                .status(RequestStatus.COMPLETED).build();
        when(repository.findPendingForUpdate()).thenReturn(List.of(event));
        when(producer.sendRequestStatusChanged(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));

        assertThrows(IllegalStateException.class,
                () -> new RequestStatusOutboxPublisher(repository, producer).publishPending());
        assertNull(event.getPublishedAt());
    }
}
