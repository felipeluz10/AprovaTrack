CREATE TABLE app.flashcard_deck (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    name VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_flashcard_deck_id_owner UNIQUE(id,owner_id),
    CONSTRAINT fk_flashcard_deck_owner FOREIGN KEY(owner_id) REFERENCES app.user_account(id)
);
CREATE UNIQUE INDEX uq_flashcard_deck_active_name ON app.flashcard_deck(owner_id,lower(name)) WHERE archived_at IS NULL;

CREATE TABLE app.flashcard (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    card_type VARCHAR(24) NOT NULL,
    front TEXT NOT NULL,
    back TEXT NOT NULL,
    explanation TEXT,
    options_json TEXT,
    next_review_date DATE,
    archived_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_flashcard_id_owner UNIQUE(id,owner_id),
    CONSTRAINT fk_flashcard_owner FOREIGN KEY(owner_id) REFERENCES app.user_account(id),
    CONSTRAINT ck_flashcard_type CHECK(card_type IN ('QUESTION_ANSWER','CLOZE','TRUE_FALSE','MULTIPLE_CHOICE'))
);
CREATE INDEX ix_flashcard_due ON app.flashcard(owner_id,next_review_date) WHERE archived_at IS NULL;

CREATE TABLE app.flashcard_deck_card (
    owner_id UUID NOT NULL,
    deck_id UUID NOT NULL,
    flashcard_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(owner_id,deck_id,flashcard_id),
    CONSTRAINT fk_flashcard_deck_card_deck FOREIGN KEY(deck_id,owner_id) REFERENCES app.flashcard_deck(id,owner_id),
    CONSTRAINT fk_flashcard_deck_card_card FOREIGN KEY(flashcard_id,owner_id) REFERENCES app.flashcard(id,owner_id)
);
CREATE TABLE app.flashcard_content (
    owner_id UUID NOT NULL,
    flashcard_id UUID NOT NULL,
    content_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(owner_id,flashcard_id,content_id),
    CONSTRAINT fk_flashcard_content_card FOREIGN KEY(flashcard_id,owner_id) REFERENCES app.flashcard(id,owner_id),
    CONSTRAINT fk_flashcard_content_content FOREIGN KEY(content_id,owner_id) REFERENCES app.learning_content(id,owner_id)
);
CREATE TABLE app.flashcard_attempt (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    flashcard_id UUID NOT NULL,
    response_text TEXT,
    rating VARCHAR(12) NOT NULL,
    confidence SMALLINT NOT NULL,
    duration_seconds INTEGER NOT NULL DEFAULT 0,
    next_review_date DATE NOT NULL,
    attempted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_flashcard_attempt_card FOREIGN KEY(flashcard_id,owner_id) REFERENCES app.flashcard(id,owner_id),
    CONSTRAINT ck_flashcard_attempt_rating CHECK(rating IN ('AGAIN','HARD','GOOD','EASY')),
    CONSTRAINT ck_flashcard_attempt_confidence CHECK(confidence BETWEEN 1 AND 5),
    CONSTRAINT ck_flashcard_attempt_duration CHECK(duration_seconds>=0)
);
CREATE INDEX ix_flashcard_attempt_card ON app.flashcard_attempt(owner_id,flashcard_id,attempted_at);
