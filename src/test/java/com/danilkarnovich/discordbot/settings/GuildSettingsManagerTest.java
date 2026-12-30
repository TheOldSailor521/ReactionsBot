package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.repository.GuildSettingsRepository;
import com.danilkarnovich.discordbot.repository.SqliteGuildSettingsRepository;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuildSettingsManagerTest {
    @ParameterizedTest
    @ValueSource(strings = {"👍", "❤️", "👩🏽‍💻", "🇺🇦", "👨‍👩‍👧‍👦"})
    void acceptsSingleEmoji(String emoji) {
        assertEquals(emoji, GuildSettings.parse(" " + emoji + " ").reaction().getName());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "👍👍", "hello", "👍!", "🏽", "<:foo:123>", "U+1F44D", "U+FFFFFF"})
    void rejectsInvalidReaction(String value) {
        assertThrows(IllegalArgumentException.class, () -> GuildSettings.parse(value));
    }

    @Test
    void validatesDirectConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new GuildSettings(null));
        assertThrows(IllegalArgumentException.class, () -> new GuildSettings(Emoji.fromUnicode("text")));
        assertThrows(IllegalArgumentException.class, () -> new GuildSettings(Emoji.fromCustom("test", 123, false)));
    }

    @Test
    void skipsInvalidStoredReactionAndAllowsCorrection() throws Exception {
        openSettings().save(1, GuildSettings.parse("👍"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO guild_settings (guild_id, reaction) VALUES (2, 'bad')");
        }
        var manager = openSettings();
        assertEquals(GuildSettings.parse("👍"), manager.getSettings(1));
        assertEquals(GuildSettings.parse("🤡"), manager.getSettings(2));
        manager.save(2, GuildSettings.parse("❤️"));
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(2));
    }

    @TempDir
    Path directory;

    private Path database;

    private GuildSettingsManager openSettings() {
        return new GuildSettingsManager(new SqliteGuildSettingsRepository(database));
    }

    @BeforeEach
    void configureStorage() {
        database = directory.resolve("data/settings.db");
    }

    @Test
    void createsEmptyDatabase() throws Exception {
        openSettings();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT count(*) FROM guild_settings")) {
            assertTrue(rows.next());
            assertEquals(0, rows.getInt(1));
        }
    }

    @Test
    void usesDefaultReactionForUnknownGuild() {
        GuildSettingsManager manager = openSettings();

        assertEquals("🤡", manager.getSettings(42).reaction().getName());
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        GuildSettings settings = new GuildSettings(Emoji.fromUnicode("👩🏽‍💻"));
        openSettings().save(42, settings);

        assertEquals(settings, openSettings().getSettings(42));
    }

    @Test
    void updatingOneGuildPreservesOtherGuilds() throws IOException {
        GuildSettingsManager manager = openSettings();
        GuildSettings first = new GuildSettings(Emoji.fromUnicode("👍"));
        GuildSettings second = new GuildSettings(Emoji.fromUnicode("❤️"));
        manager.save(1, second);
        manager.save(2, second);
        manager.save(1, first);

        GuildSettingsManager restarted = openSettings();
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @Test
    void failedSaveKeepsPreviousReactionInMemoryAndOnDisk() throws Exception {
        var manager = openSettings();
        var previous = GuildSettings.parse("👍");
        manager.save(42, previous);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TRIGGER reject_update BEFORE UPDATE ON guild_settings
                    BEGIN SELECT RAISE(ABORT, 'write rejected'); END
                    """);
        }
        var error = assertThrows(IOException.class, () -> manager.save(42, GuildSettings.parse("❤️")));
        assertInstanceOf(SQLException.class, error.getCause());
        assertEquals(previous, manager.getSettings(42));
        assertEquals(previous, openSettings().getSettings(42));
    }

    @Test
    void loadsOnceAndKeepsCachedSettingsWhenRepositoryFails() throws IOException {
        var repository = mock(GuildSettingsRepository.class);
        var previous = GuildSettings.parse("👍");
        var updated = GuildSettings.parse("❤️");
        when(repository.findAll()).thenReturn(Map.of(42L, previous));
        doThrow(new IOException("Write failed")).when(repository).save(42, updated);

        var manager = new GuildSettingsManager(repository);
        assertEquals(previous, manager.getSettings(42));
        assertThrows(IOException.class, () -> manager.save(42, updated));
        assertEquals(previous, manager.getSettings(42));
        verify(repository).findAll();
        verify(repository).save(42, updated);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsInvalidGuildIds() {
        var manager = openSettings();
        assertThrows(IllegalArgumentException.class, () -> manager.save(0, GuildSettings.parse("👍")));
    }
}
