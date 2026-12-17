-- Нужно, чтобы в одном ограничении EXCLUDE сравнивать и мастера (=), и время (&&)
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('CLIENT', 'MASTER', 'ADMIN')),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

-- user_id пустой, если клиент записался по телефону и аккаунта у него нет
CREATE TABLE customers (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT UNIQUE REFERENCES users (id),
    name       VARCHAR(120) NOT NULL,
    phone      VARCHAR(30)  NOT NULL,
    notes      TEXT,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE employees (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          BIGINT UNIQUE REFERENCES users (id),
    name             VARCHAR(120) NOT NULL,
    photo            VARCHAR(255),
    specialization   VARCHAR(200) NOT NULL,
    experience_years INT          NOT NULL DEFAULT 0 CHECK (experience_years >= 0),
    active           BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE service_categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE services (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id  BIGINT       NOT NULL REFERENCES service_categories (id),
    name         VARCHAR(150) NOT NULL,
    description  TEXT         NOT NULL DEFAULT '',
    price_from   INT          NOT NULL CHECK (price_from >= 0), -- цены в сомах
    price_to     INT          NOT NULL,
    duration_min INT          NOT NULL CHECK (duration_min > 0),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    CHECK (price_to >= price_from)
);

CREATE TABLE employee_services (
    employee_id BIGINT NOT NULL REFERENCES employees (id),
    service_id  BIGINT NOT NULL REFERENCES services (id),
    PRIMARY KEY (employee_id, service_id)
);

CREATE TABLE work_schedules (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT   NOT NULL REFERENCES employees (id),
    weekday     SMALLINT NOT NULL CHECK (weekday BETWEEN 1 AND 7), -- 1 = понедельник
    start_time  TIME     NOT NULL,
    end_time    TIME     NOT NULL,
    break_start TIME,
    break_end   TIME,
    UNIQUE (employee_id, weekday),
    CHECK (end_time > start_time),
    CHECK ((break_start IS NULL AND break_end IS NULL)
        OR (break_start IS NOT NULL AND break_end IS NOT NULL
            AND break_start >= start_time AND break_end > break_start AND break_end <= end_time))
);

CREATE TABLE time_off (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT      NOT NULL REFERENCES employees (id),
    start_at    TIMESTAMPTZ NOT NULL,
    end_at      TIMESTAMPTZ NOT NULL,
    reason      VARCHAR(200),
    CHECK (end_at > start_at)
);

CREATE TABLE bookings (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT      NOT NULL REFERENCES customers (id),
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'NO_SHOW', 'CANCELLED')),
    comment     TEXT,
    request_key UUID        NOT NULL UNIQUE, -- повторное нажатие кнопки не создаст вторую запись
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_bookings_customer ON bookings (customer_id);

CREATE TABLE booking_items (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id  BIGINT      NOT NULL REFERENCES bookings (id),
    service_id  BIGINT      NOT NULL REFERENCES services (id),
    employee_id BIGINT      NOT NULL REFERENCES employees (id),
    start_at    TIMESTAMPTZ NOT NULL,
    end_at      TIMESTAMPTZ NOT NULL,
    price_from  INT         NOT NULL CHECK (price_from >= 0), -- цена на момент записи
    price_to    INT         NOT NULL,
    active      BOOLEAN     NOT NULL DEFAULT TRUE,            -- FALSE после отмены
    CHECK (end_at > start_at),
    CHECK (price_to >= price_from),
    -- Главное правило: у мастера нет двух активных записей на пересекающееся время.
    -- '[)' значит, что запись до 11:00 и запись с 11:00 не конфликтуют.
    CONSTRAINT no_double_booking EXCLUDE USING gist (
        employee_id WITH =,
        tstzrange(start_at, end_at, '[)') WITH &&
    ) WHERE (active)
);
CREATE INDEX ix_booking_items_booking ON booking_items (booking_id);

CREATE TABLE portfolio_items (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id    BIGINT       NOT NULL REFERENCES employees (id),
    service_id     BIGINT       NOT NULL REFERENCES services (id),
    image          VARCHAR(255) NOT NULL,
    description    VARCHAR(300),
    client_consent BOOLEAN      NOT NULL DEFAULT FALSE,
    visible        BOOLEAN      NOT NULL DEFAULT FALSE,
    CHECK (NOT visible OR client_consent) -- без согласия клиента фото не публикуется
);

CREATE TABLE notifications (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id),
    type       VARCHAR(40) NOT NULL,
    text       TEXT        NOT NULL,
    read_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_user ON notifications (user_id, created_at DESC);
