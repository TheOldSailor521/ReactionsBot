package com.danilkarnovich.discordbot;

import com.danilkarnovich.discordbot.Settings.Settings;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.fellbaum.jemoji.EmojiManager;
import net.fellbaum.jemoji.Qualification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class CommandHandler extends ListenerAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandHandler.class);
    private static final String REACTION_OPTION = "reaction";

    public CommandHandler() {
        Main.api.updateCommands().addCommands(
                Commands.slash("configure", "Set the bot's reaction to messages")
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MANAGE_SERVER))
                        .addOption(OptionType.STRING, REACTION_OPTION, "Unicode emoji to use for all messages", true)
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

        Member member = event.getMember();
        if (member == null || !member.hasPermission(Permission.MANAGE_SERVER)) {
            event.reply("You need the Manage Server permission to use this command.")
                    .setEphemeral(true).queue();
            return;
        }

        String reaction = event.getOption(REACTION_OPTION, "", OptionMapping::getAsString).strip();
        if (!isValidReaction(reaction)) {
            event.reply("Please enter exactly one Unicode emoji, for example 👍.")
                    .setEphemeral(true).queue();
            return;
        }

        String response;
        try {
            Settings updated = new Settings(Emoji.fromUnicode(reaction));
            Main.settings.save(guild.getIdLong(), updated);
            LOGGER.info("Saved settings for guild {}", guild.getId());
            response = "Successfully configured";
        } catch (IOException e) {
            LOGGER.error("Failed to save settings for guild {}", guild.getId(), e);
            response = "Could not save settings. Please try again later.";
        }
        event.reply(response).queue(null, error -> LOGGER.warn("Failed to reply to /configure", error));
    }

    static boolean isValidReaction(String value) {
        return EmojiManager.getEmoji(value)
                .filter(emoji -> emoji.getQualification() != Qualification.COMPONENT)
                .isPresent();
    }
}
