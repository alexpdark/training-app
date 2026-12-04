ALTER TABLE workout_exercises
    ADD COLUMN prescribed_sets SMALLINT NOT NULL DEFAULT 0 CHECK (prescribed_sets >= 0),
    ADD COLUMN prescribed_reps VARCHAR(40) NOT NULL DEFAULT '',
    ADD COLUMN recommended_weight_kg NUMERIC(6, 2) CHECK (recommended_weight_kg >= 0),
    ADD COLUMN rest_seconds INTEGER NOT NULL DEFAULT 60 CHECK (rest_seconds >= 0),
    ADD COLUMN media_url_snapshot VARCHAR(2048);
