-- V1: initial schema. Never edit this file after it has run; add V2__... instead.

CREATE TABLE users (
  id           BIGSERIAL PRIMARY KEY,
  install_id   UUID UNIQUE NOT NULL,
  google_sub   VARCHAR(64) UNIQUE,
  email        VARCHAR(255),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Only metadata. We NEVER store the LeetCode problem text.
CREATE TABLE problems (
  slug         VARCHAR(200) PRIMARY KEY,
  title        VARCHAR(300) NOT NULL,
  difficulty   VARCHAR(10),
  pattern      VARCHAR(100),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per (problem, level). Shared by all users: this is the cost-saving cache.
CREATE TABLE hint_cache (
  id           BIGSERIAL PRIMARY KEY,
  problem_slug VARCHAR(200) NOT NULL REFERENCES problems(slug),
  level        SMALLINT NOT NULL CHECK (level BETWEEN 1 AND 3),
  content      TEXT NOT NULL,
  model        VARCHAR(100) NOT NULL,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (problem_slug, level)
);

CREATE TABLE hint_events (
  id           BIGSERIAL PRIMARY KEY,
  user_id      BIGINT NOT NULL REFERENCES users(id),
  problem_slug VARCHAR(200) NOT NULL,
  level        SMALLINT,
  type         VARCHAR(20) NOT NULL,          -- HINT | CODE_CHECK
  cache_hit    BOOLEAN NOT NULL DEFAULT false,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Speeds up "how many hints did this user use today?"
CREATE INDEX idx_hint_events_user_day ON hint_events (user_id, created_at);
