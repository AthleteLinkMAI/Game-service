package team.anonyms.athletelink.gameservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.anonyms.athletelink.gameservice.dto.BestSportDto;
import team.anonyms.athletelink.gameservice.dto.OtherSportDto;
import team.anonyms.athletelink.gameservice.dto.PlayerSportDetailsDto;
import team.anonyms.athletelink.gameservice.dto.PlayerSummaryDto;
import team.anonyms.athletelink.gameservice.dto.PlayerTotalsRow;
import team.anonyms.athletelink.gameservice.dto.RankDto;
import team.anonyms.athletelink.gameservice.entities.PlayerSportStats;
import team.anonyms.athletelink.gameservice.exceptions.ResourceNotFoundException;
import team.anonyms.athletelink.gameservice.ranks.RankTiers;
import team.anonyms.athletelink.gameservice.repositories.PlayerSportStatsRepository;
import team.anonyms.athletelink.gameservice.repositories.ShortRequestParticipantRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PlayerProfileService {
    private final PlayerSportStatsRepository playerSportStatsRepository;
    private final ShortRequestParticipantRepository participantRepository;

    @Transactional(readOnly = true)
    public PlayerSummaryDto getSummary(UUID userId) {
        requireKnownUser(userId);
        PlayerTotalsRow totals = playerSportStatsRepository.findTotalsByUserId(userId);
        int wins = Math.toIntExact(totals.wins());
        int losses = Math.toIntExact(totals.losses());
        int draws = Math.toIntExact(totals.draws());
        return new PlayerSummaryDto(userId, new PlayerSummaryDto.Summary(
                totals.sportsPlayed(), wins + losses + draws, wins, losses, draws));
    }

    @Transactional(readOnly = true)
    public PlayerSportDetailsDto getSportDetails(UUID userId, Long sportId) {
        requireKnownUser(userId);
        PlayerSportStats stats = playerSportStatsRepository
                .findByUserIdAndSportId(userId, sportId.toString())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Player has no statistics for this sport"));
        RankTiers.Tier tier = RankTiers.findByScore(stats.getScore());
        RankDto rank = new RankDto(tier.name().name(), tier.tier(), tier.scoreMin(), tier.scoreMax());
        return new PlayerSportDetailsDto(userId, sportId,
                stats.getWins() + stats.getLosses() + stats.getDraws(),
                stats.getWins(), stats.getLosses(), stats.getDraws(), stats.getScore(),
                playerSportStatsRepository.countPlayersAhead(sportId.toString(), stats.getScore()) + 1,
                rank);
    }

    @Transactional(readOnly = true)
    public Optional<BestSportDto> getBestSport(UUID userId) {
        List<PlayerSportStats> sports = getOrderedSportStats(userId);
        if (sports.isEmpty()) {
            return Optional.empty();
        }
        PlayerSportStats best = sports.getFirst();
        int roundsPlayed = best.getWins() + best.getLosses() + best.getDraws();
        double winRatePercent = roundsPlayed == 0 ? 0.0
                : Math.round(best.getWins() * 1000.0 / roundsPlayed) / 10.0;
        int score = best.getScore();
        RankTiers.Tier tier = RankTiers.findByScore(score);
        return Optional.of(new BestSportDto(Long.parseLong(best.getSportId()), score,
                RankTiers.nextRankScore(score),
                playerSportStatsRepository.countPlayersAhead(best.getSportId(), score) + 1,
                best.getWins(), winRatePercent,
                new RankDto(tier.name().name(), tier.tier(), tier.scoreMin(), tier.scoreMax())));
    }

    @Transactional(readOnly = true)
    public List<OtherSportDto> getOtherSports(UUID userId) {
        return getOrderedSportStats(userId).stream().skip(1).map(stats -> {
            int score = stats.getScore();
            RankTiers.Tier tier = RankTiers.findByScore(score);
            return new OtherSportDto(Long.parseLong(stats.getSportId()), score,
                    RankTiers.nextRankScore(score),
                    new RankDto(tier.name().name(), tier.tier(), tier.scoreMin(), tier.scoreMax()));
        }).toList();
    }

    private List<PlayerSportStats> getOrderedSportStats(UUID userId) {
        requireKnownUser(userId);
        return playerSportStatsRepository.findOrderedByUserId(userId);
    }

    private void requireKnownUser(UUID userId) {
        if (userId == null || !participantRepository.existsByUserId(userId)) {
            throw new ResourceNotFoundException("Player not found");
        }
    }

}
