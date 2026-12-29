package com.danilkarnovich.discordbot;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
        Guild guild = event.getGuild();

        if (event.getName().equals("configure")) {
            Emoji plainTextReaction = Emoji.fromUnicode(event.getOption("plaintextreaction").getAsString());
            Main.settings.getSettings(guild).setPlainTextReaction(plainTextReaction);

            if (event.getOption("attachmentreaction") != null) {
                Emoji attachmentReaction = Emoji.fromUnicode(event.getOption("attachmentreaction").getAsString());
                Main.settings.getSettings(guild).setAttachmentReaction(attachmentReaction);
            }

            if (event.getOption("linkreaction") != null) {
                Emoji linkReaction = Emoji.fromUnicode(event.getOption("linkreaction").getAsString());
                Main.settings.getSettings(guild).setLinkReaction(linkReaction);
            }

            event.reply("Successfully configured").queue();
            LOGGER.info("Configured settings. Guild: {}", guild.getName());

        }
    }
}
