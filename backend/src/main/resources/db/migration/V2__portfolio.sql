CREATE TABLE users (
    id           bigserial PRIMARY KEY,
    username     varchar(50)  NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL
);

CREATE TABLE positions (
    id        bigserial PRIMARY KEY,
    user_id   bigint        NOT NULL REFERENCES users (id),
    symbol    varchar(10)   NOT NULL,
    shares    integer       NOT NULL CHECK (shares > 0),
    buy_price numeric(14,2) NOT NULL CHECK (buy_price > 0),
    UNIQUE (user_id, symbol)
);

CREATE TABLE cash_accounts (
    user_id bigint PRIMARY KEY REFERENCES users (id),
    balance numeric(14,2) NOT NULL CHECK (balance >= 0)
);

INSERT INTO users (username, display_name) VALUES
    ('demo', 'Demo Investor'),
    ('investor2', 'Second Investor');

INSERT INTO positions (user_id, symbol, shares, buy_price)
SELECT u.id, p.symbol, p.shares, p.buy_price
FROM users u
JOIN (VALUES
    ('demo', 'AAPL', 58, 172.40),
    ('demo', 'MSFT', 27, 368.10),
    ('demo', 'NVDA', 84, 118.75),
    ('demo', 'AMZN', 56, 178.30),
    ('demo', 'GOOGL', 66, 151.20),
    ('demo', 'META', 20, 492.60),
    ('demo', 'JPM', 51, 196.45),
    ('demo', 'V', 36, 274.80),
    ('demo', 'KO', 163, 61.35),
    ('demo', 'DIS', 95, 104.90),
    ('investor2', 'AAPL', 53, 189.00),
    ('investor2', 'KO', 158, 63.10),
    ('investor2', 'TSLA', 41, 245.50)
) AS p (username, symbol, shares, buy_price) ON p.username = u.username;

INSERT INTO cash_accounts (user_id, balance)
SELECT u.id, c.balance
FROM users u
JOIN (VALUES
    ('demo', 5250.00),
    ('investor2', 2000.00)
) AS c (username, balance) ON c.username = u.username;
