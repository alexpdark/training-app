INSERT INTO workout_programs (title, description, difficulty, duration_weeks, access_type, price_stars, published)
VALUES
    ('Базовая тренировка для мужчин', 'Стартовая программа для освоения базовых движений и формирования привычки тренироваться.', 'BEGINNER', 4, 'FREE', 0, TRUE),
    ('Базовая тренировка для девушек', 'Стартовая программа с базовыми силовыми упражнениями для всего тела.', 'BEGINNER', 4, 'FREE', 0, TRUE),
    ('Набор мышечной массы', 'План силовых тренировок с постепенным увеличением нагрузки.', 'INTERMEDIATE', 8, 'PAID', 499, TRUE),
    ('Похудение', 'Силовые тренировки для поддержания активности и постепенного улучшения физической формы.', 'BEGINNER', 6, 'PAID', 499, TRUE),
    ('Силовые тренировки', 'Программа для развития силы и последовательного освоения основных упражнений.', 'ADVANCED', 8, 'PAID', 599, TRUE);

INSERT INTO program_workouts (program_id, title, sequence_no)
SELECT program.id, session.title, session.sequence_no
FROM workout_programs program
CROSS JOIN (VALUES
    ('Тренировка A', 1),
    ('Тренировка B', 2),
    ('Тренировка C', 3)
) AS session(title, sequence_no);

INSERT INTO exercises (name, technique)
VALUES
    ('Приседание с собственным весом', 'Стойте устойчиво, отводите таз назад и сгибайте колени, сохраняя спину нейтральной. Поднимайтесь без рывка.'),
    ('Отжимание', 'Удерживайте корпус прямым, опускайтесь подконтрольно и отталкивайтесь ладонями. При необходимости выполняйте с опорой на колени.'),
    ('Планка', 'Опирайтесь на предплечья, сохраняйте прямую линию тела и не задерживайте дыхание.'),
    ('Ягодичный мост', 'Лёжа на спине, поставьте стопы на пол и поднимайте таз, напрягая ягодицы без переразгибания поясницы.'),
    ('Тяга в наклоне с собственным весом', 'Сохраняйте нейтральную спину, наклоняйте корпус от таза и сводите лопатки контролируемым движением.'),
    ('Обратный выпад', 'Сделайте шаг назад, опускайтесь до комфортной глубины и возвращайтесь в исходное положение, удерживая равновесие.'),
    ('Подъём на носки', 'Встаньте устойчиво, поднимитесь на носки в полной амплитуде и медленно опуститесь.'),
    ('Bird dog', 'На четвереньках вытяните противоположные руку и ногу, удерживая таз неподвижным, затем поменяйте сторону.'),
    ('Dead bug', 'Лёжа на спине, удерживайте поясницу в нейтральном положении и попеременно опускайте противоположные руку и ногу.');

INSERT INTO program_exercises
    (program_workout_id, exercise_id, sequence_no, sets, reps, rest_seconds)
SELECT workout.id, exercise.id, assignment.sequence_no, 3, assignment.reps, 60
FROM program_workouts workout
JOIN workout_programs program ON program.id = workout.program_id
CROSS JOIN (VALUES
    (1, '8-12'),
    (2, '8-12'),
    (3, '20-30 секунд')
) AS assignment(sequence_no, reps)
JOIN exercises exercise ON exercise.name = CASE
    WHEN assignment.sequence_no = 1 THEN
        CASE workout.sequence_no
            WHEN 1 THEN 'Приседание с собственным весом'
            WHEN 2 THEN 'Ягодичный мост'
            ELSE 'Обратный выпад'
        END
    WHEN assignment.sequence_no = 2 THEN
        CASE workout.sequence_no
            WHEN 1 THEN 'Отжимание'
            WHEN 2 THEN 'Тяга в наклоне с собственным весом'
            ELSE 'Подъём на носки'
        END
    ELSE
        CASE workout.sequence_no
            WHEN 1 THEN 'Планка'
            WHEN 2 THEN 'Bird dog'
            ELSE 'Dead bug'
        END
    END;
