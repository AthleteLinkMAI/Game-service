# AthleteLink Game Service

The game service handles what happens after a game starts. The organizer records the result of every round and the participants vote to confirm it; a round they cannot agree on becomes a dispute that an admin resolves. Confirmed results change each player's rating and statistics per sport, which feed the player profiles (best sport, last game, match history), the leaderboards and the rank tiers. When every round is confirmed, the game is completed.

## Place in the architecture

See the [architecture diagram](https://gitlab.com/team-anonyms/athelete-link/documentation/-/blob/main/images/project-architecture.png), the [database scheme](https://gitlab.com/team-anonyms/athelete-link/documentation/-/blob/main/images/project-database-scheme.png) and the [documentation repository](https://gitlab.com/team-anonyms/athelete-link/documentation).

| Talks to | How | What for |
|---|---|---|
| API gateway | HTTP, incoming | The gateway forwards `/results`, `/voting`, `/players`, `/leaderboards` and `/rank-tiers` and passes the caller as the `X-User-Id` header (plus `X-User-Role` on admin routes) |
| Request service | Kafka `activity.requests.changes` (in) | Started games with their sport, number of rounds and participants, kept as a local copy |
| Request service | Kafka `game.replies` (out) | The new status of a game, for example completed when all rounds are confirmed |
| PostgreSQL | own database | Copies of games and participants, round results, votes, player statistics, outbox |

## API

All paths start with `/api/v1`. The full contract is in Swagger UI (see below).

- `POST /results` lets the organizer record the result of a round, `GET /results/by-request/{activityRequestId}` returns the results of a game
- `POST /voting` confirms or rejects a result, `GET /voting/{activityRequestId}` returns the votes
- `GET /results/disputed`, `POST /results/{roundId}/resolution` for admins
- `GET /players/{userId}` and `/players/{userId}/sports/{sportId}`, `/best-sport`, `/other-sports`, `/last-game`, `/matches/{page}/{cntPerPage}`
- `GET /leaderboards/{sportId}/{page}/{cntPerPage}`, `GET /rank-tiers`
- `GET /healthz`

## Run locally

You need JDK 25, Maven 3.9 or newer and Docker.

1. Start PostgreSQL (`localhost:5432`, user `postgres`, password `postgres`, database `game_db`) and Kafka (`localhost:9092`):

   ```sh
   docker compose up -d
   ```

   If another service's compose already runs Kafka on port 9092, start only the database: `docker compose up -d db`. The request service's compose also uses port 5432, so stop its database first.

2. Run the service on the port the gateway expects (the default `8082` is the profile service's port in the whole application):

   ```sh
   SERVER_PORT=8084 mvn spring-boot:run
   ```

   In PowerShell: `$env:SERVER_PORT = "8084"; mvn spring-boot:run`. In IntelliJ IDEA, put the variable into the run configuration of `Main`.

3. Open Swagger UI at http://localhost:8084/api/v1/swagger-ui/index.html. Without the gateway, send the caller's id yourself in the `X-User-Id` header. The health check is http://localhost:8084/api/v1/healthz.

Flyway creates the tables on start from `src/main/resources/db/migration`. Games appear here only after the request service starts them, so to try the whole flow, run the request service against the same Kafka.

| Variable | Default | Meaning |
|---|---|---|
| `SERVER_PORT` | `8082` | HTTP port; the gateway and the compose of the whole application use `8084` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/game_db` | JDBC URL of the database |
| `DB_USER`, `DB_PASSWORD` | `postgres`, `postgres` | Database credentials |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka |
| `ACTIVITY_REQUEST_CHANGES_TOPIC`, `GAME_REPLIES_TOPIC` | `activity.requests.changes`, `game.replies` | Topic names |

Logs go to the console and to `./logs/athletelink-game-service.log`.

Run the tests with `mvn test`. Two repository tests need a disposable PostgreSQL database and are skipped unless `GAME_PROJECTION_TEST_URL` (a JDBC URL) is set, with `GAME_PROJECTION_TEST_USER` and `GAME_PROJECTION_TEST_PASSWORD`.

## CI/CD

[.gitlab-ci.yml](.gitlab-ci.yml) runs `mvn test` in merge requests and in `main`. In `main` it then builds the image `kekishev/athlete-link-game-service:latest` and pushes it to Docker Hub. Then `deploy-job` runs automatically: it pulls that image on the server and recreates only `game-service`. The job needs the GitLab variables `DOCKERHUB_LOGIN`, `DOCKERHUB_PASSWORD`, `SSH_REMOTE_HOST` and `SSH_PRIVATE_KEY` (see the [documentation repository](https://gitlab.com/team-anonyms/athelete-link/documentation#gitlab-cicd-variables)).
