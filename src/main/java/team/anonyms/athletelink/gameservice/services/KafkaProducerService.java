package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import team.anonyms.athletelink.gameservice.config.KafkaTopicsProperties;
import team.anonyms.athletelink.gameservice.dto.kafka.RequestStatusChangedDto;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class KafkaProducerService {
    private final KafkaTemplate<UUID, Object> kafkaTemplate;
    private final KafkaTopicsProperties topics;

    public CompletableFuture<SendResult<UUID, Object>> sendRequestStatusChanged(RequestStatusChangedDto event) {
        return kafkaTemplate.send(topics.closeRequests(), event.requestId(), event);
    }
}
