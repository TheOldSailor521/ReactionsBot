package com.danilkarnovich.discordbot.settings;

import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.fellbaum.jemoji.EmojiManager;
import net.fellbaum.jemoji.Qualification;

public record GuildSettings(Emoji reaction) {
    public GuildSettings {
        if (reaction == null
                || reaction.getType() != Emoji.Type.UNICODE
                || EmojiManager.getEmoji(reaction.getName())
                        .filter(e -> e.getQualification() != Qualification.COMPONENT)
                        .isEmpty()) {
            throw new IllegalArgumentException("Expected one Unicode emoji");
        }
    }

    public static GuildSettings parse(String value) {
        String emoji = value.strip();
        if (emoji.startsWith("U+")) {
            throw new IllegalArgumentException("Expected literal Unicode emoji");
        }
        return new GuildSettings(Emoji.fromUnicode(emoji));
    }
}
