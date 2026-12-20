ALTER TABLE workouts
    ADD COLUMN program_id BIGINT;

UPDATE workouts workout
SET program_id = program_workout.program_id
FROM program_workouts program_workout
WHERE workout.program_workout_id = program_workout.id;

ALTER TABLE workouts
    ADD CONSTRAINT fk_workouts_program
        FOREIGN KEY (program_id) REFERENCES workout_programs (id) ON DELETE SET NULL;

CREATE INDEX idx_workouts_user_program_completed
    ON workouts (user_id, program_id, completed_at);