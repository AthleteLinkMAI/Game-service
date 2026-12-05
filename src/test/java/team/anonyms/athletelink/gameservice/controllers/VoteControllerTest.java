package team.anonyms.athletelink.gameservice.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import team.anonyms.athletelink.gameservice.dto.VoteDto;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;
import team.anonyms.athletelink.gameservice.services.VoteService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VoteControllerTest {
    private VoteService voteService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        voteService = mock(VoteService.class);
        mvc = MockMvcBuilders.standaloneSetup(new VoteController(voteService)).build();
    }

    @Test
    void postVoteReadsUserHeaderAndSnakeCaseDecision() throws Exception {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mvc.perform(post("/voting")
                        .header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityRequestId\":\"" + requestId
                                + "\",\"roundNumber\":1,\"is_agreed\":true}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<VoteToCreateDto> captor = ArgumentCaptor.forClass(VoteToCreateDto.class);
        verify(voteService).castVote(org.mockito.ArgumentMatchers.eq(userId), captor.capture());
        assertEquals(requestId, captor.getValue().activityRequestId());
        assertEquals(true, captor.getValue().is_agreed());
    }

    @Test
    void getVotesReturnsArrayWithDatabaseFields() throws Exception {
        UUID requestId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID voterId = UUID.randomUUID();
        when(voteService.getVotes(userId, requestId)).thenReturn(List.of(
                new VoteDto(UUID.randomUUID(), requestId, 1, voterId, true)));

        mvc.perform(get("/voting/{activityRequestId}", requestId)
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].activityRequestId").value(requestId.toString()))
                .andExpect(jsonPath("$[0].voterId").value(voterId.toString()))
                .andExpect(jsonPath("$[0].is_agreed").value(true));
    }
}
