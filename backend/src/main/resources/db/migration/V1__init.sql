-- Initial schema, as in docs/diagrams/04-erd.puml.

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE users (
    id            uuid         NOT NULL,
    email         varchar(255) NOT NULL,
    password_hash varchar(100) NOT NULL,
    display_name  varchar(100) NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE campaigns (
    id                uuid                   NOT NULL,
    organizer_id      uuid                   NOT NULL,
    title             varchar(150)           NOT NULL,
    description       text,
    category          varchar(30)            NOT NULL,
    image_url         varchar(500),
    base_price        numeric(10, 2)         NOT NULL,
    min_participants  integer                NOT NULL,
    max_participants  integer                NOT NULL,
    participant_count integer                NOT NULL DEFAULT 0,
    deadline          timestamptz            NOT NULL,
    pickup_address    varchar(255)           NOT NULL,
    pickup_location   geography(Point, 4326) NOT NULL,
    pickup_time       timestamptz            NOT NULL,
    status            varchar(30)            NOT NULL DEFAULT 'OPEN',
    version           bigint                 NOT NULL DEFAULT 0,
    created_at        timestamptz            NOT NULL DEFAULT now(),
    CONSTRAINT pk_campaigns PRIMARY KEY (id),
    CONSTRAINT fk_campaigns_organizer FOREIGN KEY (organizer_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_campaigns_base_price CHECK (base_price > 0),
    CONSTRAINT ck_campaigns_min_participants CHECK (min_participants > 0),
    CONSTRAINT ck_campaigns_max_participants CHECK (max_participants >= min_participants),
    CONSTRAINT ck_campaigns_participant_count CHECK (participant_count >= 0
        AND participant_count <= max_participants),
    CONSTRAINT ck_campaigns_pickup_time CHECK (pickup_time > deadline),
    CONSTRAINT ck_campaigns_category CHECK (category IN ('FOOD', 'HOME', 'GARDEN',
        'BEAUTY', 'SPORT', 'ELECTRONICS', 'OTHER')),
    CONSTRAINT ck_campaigns_status CHECK (status IN ('OPEN', 'THRESHOLD_REACHED',
        'CLOSED', 'COMPLETED', 'CANCELLED'))
);

CREATE TABLE price_tiers (
    id               uuid           NOT NULL,
    campaign_id      uuid           NOT NULL,
    min_participants integer        NOT NULL,
    unit_price       numeric(10, 2) NOT NULL,
    CONSTRAINT pk_price_tiers PRIMARY KEY (id),
    CONSTRAINT fk_price_tiers_campaign FOREIGN KEY (campaign_id)
        REFERENCES campaigns (id) ON DELETE CASCADE,
    CONSTRAINT uk_price_tiers_campaign_min_participants UNIQUE (campaign_id, min_participants),
    CONSTRAINT ck_price_tiers_min_participants CHECK (min_participants > 0),
    CONSTRAINT ck_price_tiers_unit_price CHECK (unit_price > 0)
);

CREATE TABLE participations (
    id          uuid        NOT NULL,
    campaign_id uuid        NOT NULL,
    user_id     uuid        NOT NULL,
    status      varchar(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_participations PRIMARY KEY (id),
    CONSTRAINT fk_participations_campaign FOREIGN KEY (campaign_id)
        REFERENCES campaigns (id) ON DELETE CASCADE,
    CONSTRAINT fk_participations_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_participations_campaign_user UNIQUE (campaign_id, user_id),
    CONSTRAINT ck_participations_status CHECK (status IN ('ACTIVE', 'CANCELLED', 'PICKED_UP'))
);

-- Spatial index used by ST_DWithin (D04); the benchmark drops and recreates it by this name.
CREATE INDEX idx_campaigns_pickup_location_gist ON campaigns USING gist (pickup_location);
CREATE INDEX idx_campaigns_status_deadline ON campaigns (status, deadline);
CREATE INDEX idx_campaigns_organizer_id ON campaigns (organizer_id);
CREATE INDEX idx_participations_user_id ON participations (user_id);
