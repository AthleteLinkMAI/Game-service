package team.anonyms.athletelink.gameservice.controllers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import team.anonyms.athletelink.gameservice.dto.VoteDto;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;
import team.anonyms.athletelink.gameservice.services.VoteService;

import java.util.List;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/voting")
public class VoteController {
    private final VoteService voteService;

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public void vote(@RequestHeader("X-User-Id") UUID userId, @Valid @RequestBody VoteToCreateDto voteToCreateDto) {
        log.atInfo().setMessage("API endpoint is called")
                .addKeyValue("API endpoint", "POST /api/v1/voting").log();
        voteService.castVote(userId, voteToCreateDto);
    }

    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/{activityRequestId}")
    public List<VoteDto> getAllVotesForActivityRequest(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID activityRequestId
    ) {
        log.atInfo().setMessage("API endpoint is called")
                .addKeyValue("API endpoint", "GET /api/v1/voting/{activityRequestId}").log();
        return voteService.getVotes(userId, activityRequestId);
    }
}
