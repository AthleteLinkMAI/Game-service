package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import team.anonyms.athletelink.gameservice.dto.kafka.ActivityRequestStartedDto;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaConsumerService {

    private final ObjectMapper objectMapper;
    private final RequestSnapshotService requestSnapshotService;

    @KafkaListener(topics = "${app.kafka.topics.activity-request-changes}", groupId = "${spring.application.name}")
    public void receiveActivityRequestChange(String json) {
        String eventType;
        try {
            eventType = objectMapper.readTree(json).path("type").asString(null);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Invalid Kafka event payload", exception);
        }
        if (eventType == null) {
            throw new IllegalArgumentException("Activity request event type is required");
        }
        if (!ActivityRequestStartedDto.TYPE.equals(eventType)) {
            log.atDebug().setMessage("Ignoring unrelated activity request event")
                    .addKeyValue("eventType", eventType).log();
            return;
        }
        ActivityRequestStartedDto event = parse(json, ActivityRequestStartedDto.class);
        requestSnapshotService.recordStartedRequest(event);
    }

    private <T> T parse(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Invalid Kafka event payload", exception);
        }
    }
}
