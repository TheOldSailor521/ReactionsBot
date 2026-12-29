package com.danilkarnovich.discordbot;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MainTest {
    @Test
    void requiresToken() {
        for (String value : new String[] {null, "", "  "})
            assertThrows(IllegalStateException.class, () -> Main.requireToken(value));
        assertEquals("token", Main.requireToken("token"));
    }
}
