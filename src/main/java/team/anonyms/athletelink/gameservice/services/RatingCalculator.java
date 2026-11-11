package team.anonyms.athletelink.gameservice.services;

import team.anonyms.athletelink.gameservice.enums.GameOutcome;

public final class RatingCalculator {
    private RatingCalculator() {
    }

    public static int change(int playerScore, double opponentAverageScore, GameOutcome outcome) {
        if (outcome == GameOutcome.DRAW || (outcome == GameOutcome.LOSS && playerScore == 0)) {
            return 0;
        }
        int magnitude = playerScore == 0 ? 50
                : (int) Math.min(Integer.MAX_VALUE,
                        opponentAverageScore / playerScore * 50);
        long proposed = (long) playerScore
                + (outcome == GameOutcome.WIN ? magnitude : -magnitude);
        int newScore = (int) Math.max(0, Math.min(Integer.MAX_VALUE, proposed));
        return newScore - playerScore;
    }
}
