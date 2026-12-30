package com.danilkarnovich.discordbot;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MainTest {
    @Test
    void derivesDatabaseBesideExistingSettings() {
        assertEquals(Path.of("settings.db"), Main.defaultDatabase(Path.of("settings.json")));
        assertEquals(Path.of("data/bot.db"), Main.defaultDatabase(Path.of("data/bot.json")));
        assertEquals(Path.of("data/custom.db"), Main.defaultDatabase(Path.of("data/custom")));
    }

    @Test
    void requiresToken() {
        for (String value : new String[] {null, "", "  "})
            assertThrows(IllegalStateException.class, () -> Main.requireToken(value));
        assertEquals("token", Main.requireToken("token"));
    }
}
