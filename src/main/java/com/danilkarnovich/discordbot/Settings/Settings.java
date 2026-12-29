package com.danilkarnovich.discordbot.Settings;

import net.dv8tion.jda.api.entities.emoji.Emoji;

public record Settings(Emoji plainTextReaction, Emoji attachmentReaction, Emoji linkReaction) {}
