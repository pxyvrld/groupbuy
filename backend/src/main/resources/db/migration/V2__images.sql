-- Uploaded campaign photos instead of external image URLs (D39, docs/diagrams/04-erd.puml).
-- Former image_url values are external links from local testing: they are dropped, not
-- downloaded (D39).

CREATE TABLE images (
    id         uuid        NOT NULL,
    owner_id   uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_images PRIMARY KEY (id),
    CONSTRAINT fk_images_owner FOREIGN KEY (owner_id)
        REFERENCES users (id) ON DELETE RESTRICT
);

-- Cleanup of photos not attached to any campaign, older than 24 h (D39).
CREATE INDEX idx_images_created_at ON images (created_at);

ALTER TABLE campaigns DROP COLUMN image_url;

-- One photo belongs to at most one campaign; the cleanup deletes only unattached photos.
ALTER TABLE campaigns
    ADD COLUMN image_id uuid,
    ADD CONSTRAINT fk_campaigns_image FOREIGN KEY (image_id)
        REFERENCES images (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uk_campaigns_image_id UNIQUE (image_id);
