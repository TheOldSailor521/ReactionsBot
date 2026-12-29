package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.json.JSONException;
import org.json.JSONObject;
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
        var manager = new GuildSettingsManager(file);
        assertEquals(GuildSettings.parse("👍"), manager.getSettings(1));
        for (long id : new long[] {2, 3, 4}) assertEquals(GuildSettings.parse("🤡"), manager.getSettings(id));
        manager.save(1, GuildSettings.parse("❤️"));
        var data = new JSONObject(Files.readString(file));
        assertEquals("bad", data.getJSONObject("2").getString("reaction"));
        assertTrue(data.has("x"));
        manager.save(2, GuildSettings.parse("👍"));
        assertEquals(GuildSettings.parse("👍"), new GuildSettingsManager(file).getSettings(2));
    }

    @TempDir
    Path directory;

    private Path file;

    @BeforeEach
    void configureStorage() {
        file = directory.resolve("data/settings.json");
    }

    @Test
    void createsMissingDirectoriesAndEmptyFile() throws IOException {
        new GuildSettingsManager(file);

        assertTrue(new JSONObject(Files.readString(file)).isEmpty());
    }

    @Test
    void usesDefaultReactionForUnknownGuild() {
        GuildSettingsManager manager = new GuildSettingsManager(file);

        assertEquals("🤡", manager.getSettings(42).reaction().getName());
    }

    @Test
    void usesDefaultReactionWhenStoredGuildHasNoReaction() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"42\": {}}");

        assertEquals(
                "🤡", new GuildSettingsManager(file).getSettings(42).reaction().getName());
    }

    @Test
    void restoresUnicodeReactionAfterRestart() throws IOException {
        GuildSettings settings = new GuildSettings(Emoji.fromUnicode("👩🏽‍💻"));
        new GuildSettingsManager(file).save(42, settings);

        JSONObject data = new JSONObject(Files.readString(file));
        assertEquals("👩🏽‍💻", data.getJSONObject("42").getString("reaction"));
        assertEquals(settings, new GuildSettingsManager(file).getSettings(42));
    }

    @Test
    void savingChangesOnlyTheRequestedReaction() throws IOException {
        Files.createDirectories(file.getParent());
        String original = """
                {
                    "1": {"reaction":"👍", "extra":{"flags":[true, null, 3]}},
                    "2": {"channel":"general", "options":null}
                }
                """;
        Files.writeString(file, original);
        var manager = new GuildSettingsManager(file);
        manager.save(1, GuildSettings.parse("❤️"));

        var expected = new JSONObject(original);
        expected.getJSONObject("1").put("reaction", "❤️");
        assertTrue(expected.similar(new JSONObject(Files.readString(file))));
    }

    @Test
    void updatingOneGuildPreservesOtherGuilds() throws IOException {
        GuildSettingsManager manager = new GuildSettingsManager(file);
        GuildSettings first = new GuildSettings(Emoji.fromUnicode("👍"));
        GuildSettings second = new GuildSettings(Emoji.fromUnicode("❤️"));
        manager.save(1, second);
        manager.save(2, second);
        manager.save(1, first);

        GuildSettingsManager restarted = new GuildSettingsManager(file);
        assertEquals(first, restarted.getSettings(1));
        assertEquals(second, restarted.getSettings(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{\"1\":{}} {\"2\":{}}", "{} garbage"})
    void rejectsMalformedJsonWithoutOverwritingIt(String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, contents);

        var error = assertThrows(IllegalStateException.class, () -> new GuildSettingsManager(file));
        assertInstanceOf(JSONException.class, error.getCause());
        assertEquals(contents, Files.readString(file));
    }

    @Test
    void failedSaveKeepsPreviousReactionAndCleansUpTemporaryFile() throws IOException {
        GuildSettingsManager manager = new GuildSettingsManager(file);
        GuildSettings previous = new GuildSettings(Emoji.fromUnicode("👍"));
        manager.save(42, previous);

        // A non-empty directory cannot be replaced by the temporary file.
        Files.delete(file);
        Files.createDirectory(file);
        Files.createFile(file.resolve("blocker"));

        assertThrows(IOException.class, () -> manager.save(42, new GuildSettings(Emoji.fromUnicode("❤️"))));
        assertEquals(previous, manager.getSettings(42));
        try (var files = Files.list(file.getParent())) {
            assertEquals(1, files.count());
        }
    }
}
