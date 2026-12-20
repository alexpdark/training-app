package com.fitness.platform;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class DatabaseMigrationIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void appliesAllMigrationsAndPreservesWorkoutHistoryAfterTemplateDeletion() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load();
        assertEquals(13, flyway.migrate().migrationsExecuted);

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement statement = connection.createStatement()) {
            assertTrue(hasColumn(connection, "refresh_tokens", "token_hash"));
            assertTrue(hasColumn(connection, "payment_transactions", "expires_at"));
            assertTrue(hasColumn(connection, "user_profiles", "timezone"));
            assertTrue(hasColumn(connection, "payment_transactions", "refund_confirmed_at"));
            assertTrue(hasColumn(connection, "workouts", "program_id"));

            long userId = insertAndGetId(statement, """
                    insert into users (telegram_user_id) values (123456789) returning id
                    """);
            long programId = insertAndGetId(statement, """
                    insert into workout_programs (title, description, difficulty, duration_weeks, access_type, price_stars)
                    values ('Test program', 'Test', 'BEGINNER', 1, 'FREE', 0) returning id
                    """);
            assertOnlyOneConcurrentPendingInvoice(userId, programId);
            long programWorkoutId = insertAndGetId(statement, """
                    insert into program_workouts (program_id, title, sequence_no)
                    values (%d, 'Test workout', 1) returning id
                    """.formatted(programId));
            long workoutId = insertAndGetId(statement, """
                    insert into workouts (user_id, program_id, program_workout_id, source, completed_at)
                    values (%d, %d, %d, 'PROGRAM', CURRENT_TIMESTAMP) returning id
                    """.formatted(userId, programId, programWorkoutId));

            statement.executeUpdate("delete from program_workouts where id = " + programWorkoutId);

            try (ResultSet result = statement.executeQuery(
                    "select program_workout_id, program_id from workouts where id = " + workoutId)) {
                assertTrue(result.next());
                assertNull(result.getObject("program_workout_id"));
                assertEquals(programId, result.getLong("program_id"));
            }
            try (ResultSet result = statement.executeQuery("""
                    select count(*) from workouts where user_id = %d and program_id = %d and completed_at is not null
                    """.formatted(userId, programId))) {
                assertTrue(result.next());
                assertEquals(1, result.getLong(1));
            }

            statement.executeUpdate("delete from payment_transactions where program_id = " + programId);
            statement.executeUpdate("delete from workout_programs where id = " + programId);
            try (ResultSet result = statement.executeQuery(
                    "select program_id from workouts where id = " + workoutId)) {
                assertTrue(result.next());
                assertNull(result.getObject("program_id"));
            }
        }
    }

    private void assertOnlyOneConcurrentPendingInvoice(long userId, long programId) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> insertPendingInvoice(start, userId, programId, "payload-a"));
            Future<Boolean> second = executor.submit(() -> insertPendingInvoice(start, userId, programId, "payload-b"));
            start.countDown();
            assertEquals(1, (first.get() ? 1 : 0) + (second.get() ? 1 : 0));
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean insertPendingInvoice(CountDownLatch start, long userId, long programId, String payload)
            throws Exception {
        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
            connection.setAutoCommit(false);
            start.await();
            try (PreparedStatement statement = connection.prepareStatement("""
                    insert into payment_transactions (user_id, program_id, invoice_payload, amount_stars, status)
                    values (?, ?, ?, 499, 'PENDING')
                    """)) {
                statement.setLong(1, userId);
                statement.setLong(2, programId);
                statement.setString(3, payload);
                statement.executeUpdate();
                connection.commit();
                return true;
            } catch (SQLException exception) {
                connection.rollback();
                if ("23505".equals(exception.getSQLState())) return false;
                throw exception;
            }
        }
    }

    private boolean hasColumn(Connection connection, String table, String column) throws Exception {
        try (var statement = connection.prepareStatement("""
                select 1 from information_schema.columns where table_name = ? and column_name = ?
                """)) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private long insertAndGetId(Statement statement, String sql) throws Exception {
        try (ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) throw new IllegalStateException("Insert did not return an ID");
            return result.getLong(1);
        }
    }
}