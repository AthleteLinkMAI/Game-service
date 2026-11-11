package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.kafka.ActivityRequestStartedDto;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.enums.ParticipantRole;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RequestSnapshotService {
    private final ShortActivityRequestRepository requestRepository;
    private final ShortRequestParticipantRepository participantRepository;

    @Transactional
    public void recordStartedRequest(ActivityRequestStartedDto event) {
        validate(event);
        if (requestRepository.existsById(event.requestId())) {
            return;
        }

        requestRepository.save(ShortActivityRequest.builder()
                .activityRequestId(event.requestId())
                .sportId(Long.toString(Long.parseLong(event.sportId())))
                .numberOfRounds(event.numberOfRounds())
                .organizerId(event.organizerId())
                .build());

        List<ShortRequestParticipant> participants = event.participants().stream()
                .map(item -> ShortRequestParticipant.builder()
                        .requestParticipantId(item.participantId())
                        .activityRequestId(event.requestId())
                        .userId(item.userId())
                        .role(item.role())
                        .build())
                .toList();
        participantRepository.saveAll(participants);

    }

    private void validate(ActivityRequestStartedDto event) {
        if (event == null || !ActivityRequestStartedDto.TYPE.equals(event.type())
                || event.eventId() == null || event.requestId() == null
                || event.organizerId() == null || event.sportId() == null
                || event.numberOfRounds() < 1 || event.participants() == null
                || event.participants().isEmpty()) {
            throw new IllegalArgumentException("Invalid activity request started event");
        }
        try {
            if (Long.parseLong(event.sportId()) < 1) {
                throw new IllegalArgumentException("Sport ID must be positive");
            }
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Sport ID must contain a positive number", exception);
        }

        Set<UUID> participantIds = new HashSet<>();
        Set<UUID> userIds = new HashSet<>();
        int organizers = 0;
        for (ActivityRequestStartedDto.Participant participant : event.participants()) {
            if (participant == null || participant.participantId() == null
                    || participant.userId() == null || participant.role() == null
                    || !participantIds.add(participant.participantId())
                    || !userIds.add(participant.userId())) {
                throw new IllegalArgumentException("Invalid or duplicate request participant");
            }
            if (participant.role() == ParticipantRole.ORGANIZER) {
                organizers++;
                if (!participant.userId().equals(event.organizerId())) {
                    throw new IllegalArgumentException("Organizer ID differs from participants");
                }
            }
        }
        if (organizers != 1) {
            throw new IllegalArgumentException("Exactly one organizer is required");
        }
    }
}
