-- Refresh tokens are now stored as SHA-256 hashes, so the old plaintext ones
-- can never match again. Removing them means everyone signs in once more.
DELETE FROM refresh_tokens;
ALTER TABLE refresh_tokens RENAME COLUMN token TO token_hash;

CREATE INDEX idx_transactions_user_date ON transactions (user_id, transaction_date DESC);
CREATE INDEX idx_transactions_category ON transactions (category_id);
CREATE INDEX idx_categories_user ON categories (user_id);
CREATE INDEX idx_budgets_user ON budgets (user_id);
CREATE INDEX idx_goals_user ON goals (user_id);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
