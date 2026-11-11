package team.anonyms.athletelink.gameservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import team.anonyms.athletelink.gameservice.dto.LeaderboardRow;
import team.anonyms.athletelink.gameservice.dto.PlayerTotalsRow;
import team.anonyms.athletelink.gameservice.entities.PlayerSportStats;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlayerSportStatsRepository
        extends JpaRepository<PlayerSportStats, UUID> {

    Optional<PlayerSportStats> findByUserIdAndSportId(
            UUID userId,
            String sportId
    );

    @Modifying
    @Query(value = "INSERT INTO player_sport_stats (id, user_id, sport_id, score) "
            + "VALUES (:id, :userId, :sportId, :score) "
            + "ON CONFLICT (user_id, sport_id) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(@Param("id") UUID id, @Param("userId") UUID userId,
                        @Param("sportId") String sportId, @Param("score") int score);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT stats FROM PlayerSportStats stats WHERE stats.userId = :userId AND stats.sportId = :sportId")
    Optional<PlayerSportStats> findByUserIdAndSportIdForUpdate(
            @Param("userId") UUID userId, @Param("sportId") String sportId);

    @Query(value = "SELECT * FROM player_sport_stats WHERE user_id = :userId "
            + "ORDER BY score DESC, wins DESC, sport_id::bigint ASC", nativeQuery = true)
    List<PlayerSportStats> findOrderedByUserId(
            @Param("userId") UUID userId
    );

    @Query(value = """
            SELECT
                COALESCE(SUM(wins), 0) AS wins,
                COALESCE(SUM(losses), 0) AS losses,
                COALESCE(SUM(draws), 0) AS draws,
                COUNT(*) AS "sportsPlayed"
            FROM player_sport_stats
            WHERE user_id = :userId
            """, nativeQuery = true)
    PlayerTotalsRow findTotalsByUserId(
            @Param("userId") UUID userId
    );

    @Query(value = """
        SELECT COUNT(*)
        FROM player_sport_stats
        WHERE sport_id = :sportId
          AND score > :score
        """, nativeQuery = true)
    long countPlayersAhead(
            @Param("sportId") String sportId,
            @Param("score") Integer score
    );

    @Query(value = """
            WITH ranked AS (
                SELECT
                    pss.user_id AS user_id,
                    pss.score AS score,
                    pss.wins AS wins,
                    pss.losses AS losses,
                    pss.draws AS draws,
                    RANK() OVER (
                        ORDER BY pss.score DESC
                    ) AS place
                FROM player_sport_stats pss
                WHERE pss.sport_id = :sportId
            )
            SELECT
                user_id AS "userId",
                score AS score,
                wins AS wins,
                losses AS losses,
                draws AS draws,
                place AS place
            FROM ranked
            ORDER BY score DESC, user_id ASC
            LIMIT :cntPerPage OFFSET :offset
            """, nativeQuery = true)
    List<LeaderboardRow> findLeaderboard(
            @Param("sportId") String sportId,
            @Param("cntPerPage") int cntPerPage,
            @Param("offset") long offset
    );
}
