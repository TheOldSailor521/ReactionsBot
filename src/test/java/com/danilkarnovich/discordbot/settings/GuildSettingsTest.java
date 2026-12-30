package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;

import net.dv8tion.jda.api.entities.emoji.Emoji;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuildSettingsTest {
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
}
