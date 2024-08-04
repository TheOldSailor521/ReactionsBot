package com.danilkarnovich.discordbot;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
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
        LOGGER.info("MessageListener is ready");
    }

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        User author = event.getAuthor();

        if (event.getAuthor().isBot()) return;

        Guild guild = event.getGuild();
        Message message = event.getMessage();
        Emoji reaction;

        if (MessageValidator.hasAttachment(message)) {
            reaction = Main.settings.getSettings(guild).getAttachmentReaction();
        } else if (MessageValidator.hasLink(message)) {
            reaction = Main.settings.getSettings(guild).getLinkReaction();
        } else {
            reaction = Main.settings.getSettings(guild).getPlainTextReaction();
        }

        event.getMessage().addReaction(reaction).queue();
        LOGGER.info("Added reaction. Guild: {}; Channel: {}; Author: {}", guild.getName(), message.getChannel().getName(), author.getName());
    }
}
