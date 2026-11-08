package team.anonyms.athletelink.gameservice.controllers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import team.anonyms.athletelink.gameservice.dto.VoteDto;
import team.anonyms.athletelink.gameservice.dto.VoteToCreateDto;

import java.util.List;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/voting")
public class VoteController {
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public void vote(@RequestHeader("X-User-Id") UUID userId, @RequestBody VoteToCreateDto voteToCreateDto) {
    }

    @ResponseStatus(HttpStatus.OK)
    @GetMapping("/{activityRequestId}")
    public List<VoteDto> getAllVotesForActivityRequest(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID activityRequestId
    ) {
        return null;
    }
}
