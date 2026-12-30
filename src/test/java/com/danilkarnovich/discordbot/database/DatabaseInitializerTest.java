package com.danilkarnovich.discordbot.database;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

class DatabaseInitializerTest {
    @Test
    void rejectsCorruptDatabaseWithoutReplacingIt(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        var contents = new byte[512];
        contents[0] = 42;
        Files.write(file, contents);

        var error = assertThrows(IllegalStateException.class, () -> DatabaseInitializer.initialize(file));
        assertInstanceOf(SQLException.class, error.getCause());
        assertArrayEquals(contents, Files.readAllBytes(file));
    }

    @Test
    void rejectsFileInPlaceOfParentDirectory(@TempDir Path directory) throws Exception {
        var parent = Files.writeString(directory.resolve("data"), "existing file");
        var error = assertThrows(
                IllegalStateException.class, () -> DatabaseInitializer.initialize(parent.resolve("settings.db")));
        assertInstanceOf(IOException.class, error.getCause());
        assertEquals("existing file", Files.readString(parent));
    }

    @Test
    void failedSchemaCommitLeavesEmptyDatabaseReadyForRetry(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        try (var reader = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = reader.createStatement()) {
            // In rollback journal mode a reader permits writes but blocks the exclusive commit lock.
            sql.execute("PRAGMA journal_mode = DELETE");
            reader.setAutoCommit(false);
            try (var rows = sql.executeQuery("SELECT count(*) FROM sqlite_schema")) {
                assertTrue(rows.next());
                assertEquals(0, rows.getInt(1));
            }
            var error = assertThrows(IllegalStateException.class, () -> DatabaseInitializer.initialize(file));
            var cause = assertInstanceOf(SQLiteException.class, error.getCause());
            assertEquals(SQLiteErrorCode.SQLITE_BUSY, cause.getResultCode());
            reader.rollback();
        }

        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            try (var version = sql.executeQuery("PRAGMA user_version")) {
                assertTrue(version.next());
                assertEquals(0, version.getInt(1));
            }
            try (var tables = sql.executeQuery("SELECT count(*) FROM sqlite_schema WHERE name = 'guild_settings'")) {
                assertTrue(tables.next());
                assertEquals(0, tables.getInt(1));
            }
        }
        var dao = DatabaseInitializer.initialize(file);
        assertEquals(1, dao.queryRawValue("PRAGMA user_version"));
        assertEquals(0, dao.countOf());
    }

    @Test
    void generatedSchemaEnforcesGuildAndReactionConstraints(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        DatabaseInitializer.initialize(file);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO guild_settings VALUES (1, '👍')");
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (1, '🔥')"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (0, '🔥')"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO guild_settings VALUES (2, NULL)"));
        }
    }

    @Test
    void rejectsNewerSchema(@TempDir Path directory) throws Exception {
        var file = directory.resolve("settings.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement()) {
            sql.executeUpdate("PRAGMA user_version = 2");
        }
        var error = assertThrows(IllegalStateException.class, () -> DatabaseInitializer.initialize(file));
        assertTrue(error.getCause().getMessage().contains("Unsupported settings schema 2"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var sql = connection.createStatement();
                var version = sql.executeQuery("PRAGMA user_version")) {
            assertTrue(version.next());
            assertEquals(2, version.getInt(1));
        }
    }

    @Test
    void initializesOnceAndPreservesData(@TempDir Path directory) throws Exception {
        var file = directory.resolve("data/settings.db");
        var dao = DatabaseInitializer.initialize(file);
        assertEquals(1, dao.queryRawValue("PRAGMA user_version"));
        dao.executeRawNoArgs("INSERT INTO guild_settings VALUES (1, '👍')");

        var reopened = DatabaseInitializer.initialize(file);
        assertEquals(1, reopened.countOf());
    }
}
