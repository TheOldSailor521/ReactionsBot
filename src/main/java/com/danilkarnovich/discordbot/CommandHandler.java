package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.Settings.Settings;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class CommandHandler extends ListenerAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandHandler.class);

    public CommandHandler() {
        Main.api.updateCommands().addCommands(
                Commands.slash("configure", "Configure emojis bot reacts with")
                        .addOption(OptionType.STRING, "plaintextreaction", "if message doesn't have any attachment or link, bot uses this reaction", true)
                        .addOption(OptionType.STRING, "attachmentreaction", "if message has any attachment, bot uses this reaction", false)
                        .addOption(OptionType.STRING, "linkreaction", "if message has any link, bot uses this reaction", false)
        ).queue(null, error -> LOGGER.error("Failed to register commands", error));
    }

    @Override
    public void onReady(ReadyEvent event) {
        LOGGER.info("CommandHandler is ready");
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("configure")) return;

        Guild guild = event.getGuild();
        if (guild == null) {
            event.reply("This command is only available in a server.").queue();
            return;
        }

        String response;
        try {
            Settings current = Main.settings.getSettings(guild.getIdLong());
            Settings updated = new Settings(
                    Emoji.fromUnicode(event.getOption("plaintextreaction").getAsString()),
                    event.getOption("attachmentreaction", current.attachmentReaction(), o -> Emoji.fromUnicode(o.getAsString())),
                    event.getOption("linkreaction", current.linkReaction(), o -> Emoji.fromUnicode(o.getAsString())));
            Main.settings.save(guild.getIdLong(), updated);
            LOGGER.info("Saved settings for guild {}", guild.getId());
            response = "Successfully configured";
        } catch (IllegalArgumentException e) {
            LOGGER.warn("Invalid reaction for guild {}", guild.getId(), e);
            response = "Invalid reaction. Please use a Unicode emoji.";
        } catch (IOException e) {
            LOGGER.error("Failed to save settings for guild {}", guild.getId(), e);
            response = "Could not save settings. Please try again later.";
        }
        event.reply(response).queue(null, error -> LOGGER.warn("Failed to reply to /configure", error));
    }
}
