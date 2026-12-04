package team.anonyms.athletelink.gameservice.controllers;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import team.anonyms.athletelink.gameservice.dto.CreateRoundResultDto;
import team.anonyms.athletelink.gameservice.dto.RoundResultDetailsDto;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;
import team.anonyms.athletelink.gameservice.enums.GameResultStatus;
import team.anonyms.athletelink.gameservice.services.RoundResultService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RoundResultPostControllerTest {
    @Test
    void postResultReadsJsonAndReturnsPendingDetails() throws Exception {
        RoundResultService service = mock(RoundResultService.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new RoundResultQueryController(service)).build();
        UUID requestId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        when(service.createRoundResult(org.mockito.ArgumentMatchers.eq(organizerId),
                org.mockito.ArgumentMatchers.any())).thenReturn(new RoundResultDetailsDto(
                UUID.randomUUID(), requestId, 1, "Шахматы", GameResultStatus.PENDING,
                Instant.parse("2026-11-11T12:00:00Z"),
                List.of(new RoundResultDetailsDto.PlayerResultDto(playerId, GameOutcome.WIN, 0))));

        mvc.perform(post("/results")
                        .header("X-User-Id", organizerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityRequestId\":\"" + requestId
                                + "\",\"roundNumber\":1,\"players\":[{\"userId\":\""
                                + playerId + "\",\"outcome\":\"WIN\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.players[0].ratingChange").value(0));

        ArgumentCaptor<CreateRoundResultDto> captor = ArgumentCaptor.forClass(CreateRoundResultDto.class);
        verify(service).createRoundResult(org.mockito.ArgumentMatchers.eq(organizerId), captor.capture());
        assertEquals(requestId, captor.getValue().activityRequestId());
        assertEquals(playerId, captor.getValue().players().getFirst().userId());
    }
}
