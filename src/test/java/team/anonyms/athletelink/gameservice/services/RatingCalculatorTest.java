package team.anonyms.athletelink.gameservice.services;

import org.junit.jupiter.api.Test;
import team.anonyms.athletelink.gameservice.enums.GameOutcome;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RatingCalculatorTest {
    @Test
    void losingAtBronzeFloorDoesNotReduceScore() {
        assertEquals(0, RatingCalculator.change(0, 1000, GameOutcome.LOSS));
        assertEquals(50, RatingCalculator.change(0, 1000, GameOutcome.WIN));
    }
}
