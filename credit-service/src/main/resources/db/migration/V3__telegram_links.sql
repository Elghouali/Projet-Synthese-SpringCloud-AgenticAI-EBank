CREATE TABLE telegram_links (
  telegram_user_id BIGINT PRIMARY KEY,
  customer_id BIGINT NOT NULL,
  linked_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT uq_telegram_customer UNIQUE (customer_id)
);
CREATE TABLE telegram_link_codes (
  customer_id BIGINT PRIMARY KEY,
  code_hash VARCHAR(64) NOT NULL,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  used_by BIGINT,
  CONSTRAINT uq_telegram_code UNIQUE (code_hash)
);
CREATE TABLE telegram_link_attempts (
  telegram_user_id BIGINT PRIMARY KEY,
  failures INTEGER NOT NULL,
  window_ends_at TIMESTAMP WITH TIME ZONE NOT NULL
);
