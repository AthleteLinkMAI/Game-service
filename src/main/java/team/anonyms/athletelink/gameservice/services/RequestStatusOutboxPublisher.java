package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.kafka.RequestStatusChangedDto;
import team.anonyms.athletelink.gameservice.entities.RequestStatusOutbox;
import team.anonyms.athletelink.gameservice.repositories.RequestStatusOutboxRepository;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RequestStatusOutboxPublisher {
    private final RequestStatusOutboxRepository outboxRepository;
    private final KafkaProducerService kafkaProducerService;

    @Scheduled(fixedDelayString = "${app.kafka.outbox.poll-delay-ms:5000}")
    @Transactional
    public void publishPending() {
        for (RequestStatusOutbox entry : outboxRepository.findPendingForUpdate()) {
            try {
                kafkaProducerService.sendRequestStatusChanged(new RequestStatusChangedDto(
                        entry.getEventId(), entry.getRequestId(), entry.getStatus()))
                        .get(10, TimeUnit.SECONDS);
                entry.setPublishedAt(Instant.now());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while publishing request status", exception);
            } catch (Exception exception) {
                throw new IllegalStateException("Could not publish request status", exception);
            }
        }
    }
}
