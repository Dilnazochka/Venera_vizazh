-- Telegram-чат, куда приходят уведомления пользователя
ALTER TABLE users ADD COLUMN telegram_chat_id BIGINT;

-- Одноразовый код из ссылки t.me/бот?start=код: по нему бот узнаёт, чей это Telegram
CREATE TABLE telegram_links (
    code       VARCHAR(40) PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
