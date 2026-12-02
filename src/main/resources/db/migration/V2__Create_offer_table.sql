CREATE TABLE offer (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    quantity    INTEGER NOT NULL CHECK (quantity > 0),
    category    VARCHAR(50) NOT NULL,
    good_until  TIMESTAMPTZ NOT NULL,
    status      VARCHAR(20) NOT NULL CHECK (status IN ('OPEN', 'CLAIMED', 'EXPIRED')),
    donor       VARCHAR(255) NOT NULL,
    claimed_by  VARCHAR(255),
    version     INTEGER NOT NULL
);
