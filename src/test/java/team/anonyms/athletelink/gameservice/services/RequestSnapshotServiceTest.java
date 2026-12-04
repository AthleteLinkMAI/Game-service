package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import team.anonyms.athletelink.gameservice.dto.kafka.ActivityRequestStartedDto;
import team.anonyms.athletelink.gameservice.entities.ShortActivityRequest;
import team.anonyms.athletelink.gameservice.entities.ShortRequestParticipant;
import team.anonyms.athletelink.gameservice.enums.ParticipantRole;
import team.anonyms.athletelink.gameservice.enums.RequestStatus;
import team.anonyms.athletelink.gameservice.repositories.ShortActivityRequestRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RequestSnapshotServiceTest {
    @Mock ShortActivityRequestRepository requestRepository;
    @Mock ShortRequestParticipantRepository participantRepository;
    RequestSnapshotService service;

    @BeforeEach
    void setUp() {
        service = new RequestSnapshotService(requestRepository, participantRepository);
    }

    @Test
    void startEventCopiesParticipantAndUserIds() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID organizerParticipantId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID playerParticipantId = UUID.randomUUID();
        var event = event(requestId, organizerId, List.of(
                new ActivityRequestStartedDto.Participant(
                        organizerParticipantId, organizerId, ParticipantRole.ORGANIZER),
                new ActivityRequestStartedDto.Participant(
                        playerParticipantId, playerId, ParticipantRole.PLAYER)));

        service.recordStartedRequest(event);

        ArgumentCaptor<ShortActivityRequest> requestCaptor = ArgumentCaptor.forClass(ShortActivityRequest.class);
        verify(requestRepository).save(requestCaptor.capture());
        assertEquals("Настольный теннис", requestCaptor.getValue().getSportId());
        assertEquals(RequestStatus.ACTIVE, requestCaptor.getValue().getStatus());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ShortRequestParticipant>> captor = ArgumentCaptor.forClass(List.class);
        verify(participantRepository).saveAll(captor.capture());
        assertEquals(playerParticipantId, captor.getValue().get(1).getRequestParticipantId());
        assertEquals(playerId, captor.getValue().get(1).getUserId());
    }

    @Test
    void repeatedStartEventDoesNotCopyParticipantsAgain() {
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        var event = event(requestId, organizerId, List.of(
                new ActivityRequestStartedDto.Participant(
                        UUID.randomUUID(), organizerId, ParticipantRole.ORGANIZER)));
        when(requestRepository.existsById(requestId)).thenReturn(true);

        service.recordStartedRequest(event);

        verify(requestRepository, never()).save(any());
        verifyNoInteractions(participantRepository);
    }

    @Test
    void duplicateUserInEventIsRejected() {
        UUID userId = UUID.randomUUID();
        var event = event(UUID.randomUUID(), userId, List.of(
                new ActivityRequestStartedDto.Participant(
                        UUID.randomUUID(), userId, ParticipantRole.ORGANIZER),
                new ActivityRequestStartedDto.Participant(
                        UUID.randomUUID(), userId, ParticipantRole.PLAYER)));
        assertThrows(IllegalArgumentException.class, () -> service.recordStartedRequest(event));
        verifyNoInteractions(requestRepository, participantRepository);
    }

    @Test
    void blankSportIdIsRejected() {
        UUID organizerId = UUID.randomUUID();
        var event = new ActivityRequestStartedDto(ActivityRequestStartedDto.TYPE, UUID.randomUUID(),
                UUID.randomUUID(), " ", 3, organizerId, List.of(
                        new ActivityRequestStartedDto.Participant(
                                UUID.randomUUID(), organizerId, ParticipantRole.ORGANIZER)));
        assertThrows(IllegalArgumentException.class, () -> service.recordStartedRequest(event));
        verifyNoInteractions(requestRepository, participantRepository);
    }

    // core-service identifies a sport by its name
    private ActivityRequestStartedDto event(
            UUID requestId, UUID organizerId, List<ActivityRequestStartedDto.Participant> participants) {
        return new ActivityRequestStartedDto(ActivityRequestStartedDto.TYPE, UUID.randomUUID(),
                requestId, "Настольный теннис", 3, organizerId, participants);
    }
}
