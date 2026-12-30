package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.repository.GuildSettingsRepository;
import com.danilkarnovich.discordbot.repository.SqliteGuildSettingsRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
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
    void isolatesInvalidEntriesAndPreservesThemOnSave() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, """
{"1":{"reaction":"👍"},"2":{"reaction":"bad"},"3":null,"x":{},"4":{"reaction":42}}
""");
        var manager = openSettings();
        assertEquals(GuildSettings.parse("👍"), manager.getSettings(1));
        for (long id : new long[] {2, 3, 4}) assertEquals(GuildSettings.parse("🤡"), manager.getSettings(id));
        manager.save(1, GuildSettings.parse("❤️"));
        assertTrue(Files.readString(file).contains("bad"));
        manager.save(2, GuildSettings.parse("👍"));
        assertEquals(GuildSettings.parse("👍"), openSettings().getSettings(2));
    }

    @TempDir
    Path directory;

    private Path file;
    private Path database;

    private GuildSettingsManager openSettings() {
        return new GuildSettingsManager(new SqliteGuildSettingsRepository(database, file));
    }

    @BeforeEach
    void configureStorage() {
        database = directory.resolve("data/settings.db");
        file = directory.resolve("data/settings.json");
    }

    @Test
    void createsDatabaseWithoutCreatingLegacyJson() throws Exception {
        openSettings();
        assertFalse(Files.exists(file));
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
    void usesDefaultReactionWhenStoredGuildHasNoReaction() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"42\": {}}");

        assertEquals("🤡", openSettings().getSettings(42).reaction().getName());
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        GuildSettings settings = new GuildSettings(Emoji.fromUnicode("👩🏽‍💻"));
        openSettings().save(42, settings);

        assertEquals(settings, openSettings().getSettings(42));
    }

    @Test
    void importsOnlyOnceAndLeavesOriginalJsonIntact() throws IOException {
        Files.createDirectories(file.getParent());
        String original = """
                {
                    "1": {"reaction":"👍", "extra":{"flags":[true, null, 3]}},
                    "2": {"channel":"general", "options":null}
                }
                """;
        Files.writeString(file, original);
        var manager = openSettings();
        manager.save(1, GuildSettings.parse("❤️"));

        assertEquals(original, Files.readString(file));
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(1));
        Files.writeString(file, "{");
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(1));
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

    @ParameterizedTest
    @ValueSource(strings = {"{", "{\"1\":{}} {\"2\":{}}", "{} garbage"})
    void rejectsMalformedJsonWithoutOverwritingIt(String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, contents);

        var error = assertThrows(IllegalStateException.class, () -> openSettings());
        assertInstanceOf(JSONException.class, error.getCause());
        assertEquals(contents, Files.readString(file));
        Files.writeString(file, "{\"1\":{\"reaction\":\"👍\"}}");
        assertEquals(GuildSettings.parse("👍"), openSettings().getSettings(1));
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
    void rejectsOverlappingPaths() {
        assertThrows(IllegalArgumentException.class, () -> new SqliteGuildSettingsRepository(file, file));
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
