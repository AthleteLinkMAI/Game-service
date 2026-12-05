package team.anonyms.athletelink.gameservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import team.anonyms.athletelink.gameservice.dto.DisputedRoundDto;
import team.anonyms.athletelink.gameservice.dto.RoundResolutionDto;
import team.anonyms.athletelink.gameservice.services.DisputeService;

import java.util.List;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/results")
@Tag(name = "Disputes")
public class DisputeController {
    private final DisputeService disputeService;

    @GetMapping("/disputed")
    @Operation(summary = "Admin: rounds whose voting ended in a conflict")
    public List<DisputedRoundDto> getDisputedRounds(@RequestHeader("X-User-Role") String role) {
        log.atInfo().setMessage("API endpoint is called")
                .addKeyValue("API endpoint", "GET /api/v1/results/disputed").log();
        return disputeService.getDisputedRounds(role);
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PostMapping("/{roundId}/resolution")
    @Operation(summary = "Admin: confirm or annul a disputed round")
    public void resolve(
            @RequestHeader("X-User-Role") String role,
            @PathVariable("roundId") UUID roundId,
            @Valid @RequestBody RoundResolutionDto dto
    ) {
        log.atInfo().setMessage("API endpoint is called")
                .addKeyValue("API endpoint", "POST /api/v1/results/{roundId}/resolution")
                .addKeyValue("roundId", roundId).log();
        disputeService.resolve(role, roundId, dto.confirmed());
    }
}
