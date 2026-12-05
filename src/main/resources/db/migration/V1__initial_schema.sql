CREATE TYPE game_result_status AS ENUM (
    'PENDING',
    'CONFIRMED',
    'DISPUTED'
);

CREATE TYPE game_outcome AS ENUM (
    'WIN',
    'LOSS',
    'DRAW'
);

CREATE TABLE short_activity_request (
    activity_request_id UUID PRIMARY KEY,
    sport_id VARCHAR(100) NOT NULL,
    number_of_rounds INT NOT NULL CHECK (number_of_rounds > 0),
    organizer_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE short_request_participant (
    request_participant_id UUID PRIMARY KEY,
    activity_request_id UUID NOT NULL REFERENCES short_activity_request(activity_request_id),
    user_id UUID NOT NULL,
    role VARCHAR(32) NOT NULL,
    CONSTRAINT uq_short_request_participant_request_user UNIQUE (activity_request_id, user_id)
);

CREATE TABLE round_results (
    id UUID PRIMARY KEY,
    activity_request_id UUID NOT NULL REFERENCES short_activity_request(activity_request_id),
    round_number INT NOT NULL CHECK (round_number > 0),
    status game_result_status NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_round_results_request_round UNIQUE (activity_request_id, round_number)
);

CREATE TABLE player_round_results (
    id UUID PRIMARY KEY,
    round_result_id UUID NOT NULL REFERENCES round_results(id) ON DELETE CASCADE,
    request_participant_id UUID NOT NULL REFERENCES short_request_participant(request_participant_id),
    outcome game_outcome NOT NULL,
    rating_change INT NOT NULL DEFAULT 0,
    CONSTRAINT uq_player_round_results_round_participant
        UNIQUE (round_result_id, request_participant_id)
);

CREATE TABLE player_sport_stats (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    sport_id VARCHAR(100) NOT NULL,
    wins INT NOT NULL DEFAULT 0,
    losses INT NOT NULL DEFAULT 0,
    draws INT NOT NULL DEFAULT 0,
    score INT NOT NULL DEFAULT 0,
    CONSTRAINT uq_player_sport_stats_user_sport UNIQUE (user_id, sport_id),
    CONSTRAINT chk_player_sport_stats_wins_non_negative CHECK (wins >= 0),
    CONSTRAINT chk_player_sport_stats_losses_non_negative CHECK (losses >= 0),
    CONSTRAINT chk_player_sport_stats_draws_non_negative CHECK (draws >= 0),
    CONSTRAINT chk_player_sport_stats_score_non_negative CHECK (score >= 0)
);

CREATE TABLE vote (
    id UUID PRIMARY KEY,
    activity_request_id UUID NOT NULL REFERENCES short_activity_request(activity_request_id),
    round_number INT NOT NULL CHECK (round_number > 0),
    voter_id UUID NOT NULL REFERENCES short_request_participant(request_participant_id),
    is_agreed BOOLEAN NOT NULL,
    CONSTRAINT uq_vote_request_round_voter UNIQUE (activity_request_id, round_number, voter_id)
);

CREATE TABLE request_status_outbox (
    event_id UUID PRIMARY KEY,
    request_id UUID NOT NULL UNIQUE REFERENCES short_activity_request(activity_request_id),
    status VARCHAR(32) NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_short_request_participant_request ON short_request_participant(activity_request_id);
CREATE INDEX idx_short_request_participant_user ON short_request_participant(user_id);
CREATE INDEX idx_player_round_results_participant ON player_round_results(request_participant_id);
CREATE INDEX idx_player_sport_stats_user ON player_sport_stats(user_id);
CREATE INDEX idx_player_sport_stats_sport_score ON player_sport_stats(sport_id, score DESC);
CREATE INDEX idx_vote_request_round ON vote(activity_request_id, round_number);
CREATE INDEX idx_request_status_outbox_pending ON request_status_outbox(event_id)
    WHERE published_at IS NULL;
