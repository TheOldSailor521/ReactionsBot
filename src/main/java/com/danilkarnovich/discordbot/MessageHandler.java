package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.Settings.Settings;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageHandler extends ListenerAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(MessageHandler.class);

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info("MessageHandler is ready");
    }

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (!event.isFromGuild() || event.getAuthor().isBot()) return;

        Guild guild = event.getGuild();
        Message message = event.getMessage();
        Settings settings = Main.settings.getSettings(guild.getIdLong());
        Emoji reaction;

        if (MessageValidator.hasAttachment(message)) {
            reaction = settings.attachmentReaction();
        } else if (MessageValidator.hasLink(message)) {
            reaction = settings.linkReaction();
        } else {
            reaction = settings.plainTextReaction();
        }

        message.addReaction(reaction).queue(
                ignored -> LOGGER.debug("Added reaction to message {}", message.getId()),
                error -> LOGGER.warn("Failed to react to message {} in guild {}", message.getId(), guild.getId(), error));
    }
}
