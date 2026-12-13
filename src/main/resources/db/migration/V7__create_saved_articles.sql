-- The articles a reader has saved ("my saved news")
CREATE TABLE saved_articles (
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    article_id BIGINT      NOT NULL REFERENCES articles (id) ON DELETE CASCADE,
    saved_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- One article can be saved by one user only once
    PRIMARY KEY (user_id, article_id)
);

-- A user's list, newest saved first
CREATE INDEX idx_saved_articles_user_time ON saved_articles (user_id, saved_at DESC);
-- Deleting an article finds the rows to remove through this
CREATE INDEX idx_saved_articles_article ON saved_articles (article_id);
