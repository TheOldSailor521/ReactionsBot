package com.danilkarnovich.discordbot.handler;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import com.danilkarnovich.discordbot.settings.GuildSettingsManager;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionHook;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class CommandHandler extends ListenerAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandHandler.class);
    private static final String CONFIGURE_COMMAND = "configure";
    private static final String REACTION_OPTION = "reaction";

    private final GuildSettingsManager settingsManager;

    private final ConcurrentHashMap<Long, CompletableFuture<Void>> pending = new ConcurrentHashMap<>();

    public CommandHandler(GuildSettingsManager settingsManager) {
        this.settingsManager = settingsManager;
    }

    public static SlashCommandData configureCommand() {
        return Commands.slash(CONFIGURE_COMMAND, "Set the bot's reaction to messages")
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MANAGE_SERVER))
                .addOption(OptionType.STRING, REACTION_OPTION, "Unicode emoji to use for all messages", true);
    }

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info("CommandHandler is ready");
    }

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!CONFIGURE_COMMAND.equals(event.getName())) {
            return;
        }

        Guild guild = event.getGuild();
        if (guild == null) {
            event.reply("This command is only available in a server.").queue(null, CommandHandler::replyFailed);
            return;
        }

        Member member = event.getMember();
        if (member == null || !member.hasPermission(Permission.MANAGE_SERVER)) {
            event.reply("You need the Manage Server permission to use this command.")
                    .setEphemeral(true)
                    .queue(null, CommandHandler::replyFailed);
            return;
        }

        GuildSettings updated;
        try {
            updated = GuildSettings.parse(event.getOption(REACTION_OPTION, "", OptionMapping::getAsString));
        } catch (IllegalArgumentException e) {
            event.reply("Please enter exactly one Unicode emoji, for example 👍.")
                    .setEphemeral(true)
                    .queue(null, CommandHandler::replyFailed);
            return;
        }
        enqueue(event, guild.getIdLong(), updated);
    }

    private synchronized void enqueue(SlashCommandInteractionEvent event, long guildId, GuildSettings updated) {
        // Acknowledge immediately, but save in arrival order even if Discord replies out of order.
        var acknowledgment = event.deferReply().submit();
        var previous = pending.getOrDefault(guildId, CompletableFuture.completedFuture(null));
        var current = previous.thenCompose(ignored -> acknowledgment)
                .thenAcceptAsync(hook -> save(guildId, updated, hook), Thread::startVirtualThread)
                .exceptionally(error -> {
                    replyFailed(error);
                    return null;
                });
        pending.put(guildId, current);
        current.whenComplete((ignored, error) -> pending.remove(guildId, current));
    }

    private void save(long guildId, GuildSettings updated, InteractionHook hook) {
        String response;
        try {
            settingsManager.save(guildId, updated);
            LOGGER.info("Saved settings for guild {}", guildId);
            response = "Successfully configured";
        } catch (IOException e) {
            LOGGER.error("Failed to save settings for guild {}", guildId, e);
            response = "Could not save settings. Please try again later.";
        }
        hook.editOriginal(response).queue(null, CommandHandler::replyFailed);
    }

    private static void replyFailed(Throwable error) {
        LOGGER.warn("Failed to reply to /configure", error);
    }
}
