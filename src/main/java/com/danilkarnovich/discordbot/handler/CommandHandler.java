package com.danilkarnovich.discordbot.handler;

import com.danilkarnovich.discordbot.settings.GuildSettings;
import com.danilkarnovich.discordbot.settings.GuildSettingsService;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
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

public class CommandHandler extends ListenerAdapter {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandHandler.class);
    private static final String CONFIGURE_COMMAND = "configure";
    private static final String REACTION_OPTION = "reaction";

    private final GuildSettingsService settingsService;

    private final ConcurrentHashMap<Long, CompletableFuture<Void>> pending = new ConcurrentHashMap<>();

    public CommandHandler(GuildSettingsService settingsService) {
        this.settingsService = settingsService;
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
            reject(event, "This command is only available in a server.");
            return;
        }

        Member member = event.getMember();
        if (member == null || !member.hasPermission(Permission.MANAGE_SERVER)) {
            reject(event, "You need the Manage Server permission to use this command.");
            return;
        }

        GuildSettings updated;
        try {
            updated = GuildSettings.parse(event.getOption(REACTION_OPTION, "", OptionMapping::getAsString));
        } catch (IllegalArgumentException e) {
            reject(event, "Please enter exactly one Unicode emoji, for example 👍.");
            return;
        }
        enqueue(event, guild.getIdLong(), updated);
    }

    private static void reject(SlashCommandInteractionEvent event, String message) {
        try {
            var reply = event.reply(message);
            if (event.getGuild() != null) reply = reply.setEphemeral(true);
            reply.queue(null, CommandHandler::replyFailed);
        } catch (RuntimeException error) {
            replyFailed(error);
        }
    }

    private synchronized void enqueue(SlashCommandInteractionEvent event, long guildId, GuildSettings updated) {
        // Acknowledge immediately, but save in arrival order even if Discord replies out of order.
        CompletableFuture<InteractionHook> acknowledgment;
        try {
            acknowledgment = event.deferReply().submit();
        } catch (RuntimeException error) {
            LOGGER.warn("Failed to acknowledge /configure for guild {}", guildId, error);
            return;
        }
        var previous = pending.getOrDefault(guildId, CompletableFuture.completedFuture(null));
        var current = previous.thenCompose(ignored -> acknowledgment)
                .<Void>handleAsync(
                        (hook, error) -> {
                            if (error != null) {
                                LOGGER.warn("Failed to acknowledge /configure for guild {}", guildId, error);
                            } else {
                                save(guildId, updated, hook);
                            }
                            return null;
                        },
                        Thread::startVirtualThread)
                .exceptionally(error -> {
                    LOGGER.error("Unexpected failure processing /configure for guild {}", guildId, error);
                    return null;
                });
        pending.put(guildId, current);
        current.whenComplete((ignored, error) -> pending.remove(guildId, current));
    }

    private void save(long guildId, GuildSettings updated, InteractionHook hook) {
        String response;
        try {
            settingsService.save(guildId, updated);
            LOGGER.info("Saved settings for guild {}", guildId);
            response = "Successfully configured";
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to save settings for guild {}", guildId, e);
            response = "Could not save settings. Please try again later.";
        }
        try {
            hook.editOriginal(response).queue(null, error -> replyFailed(guildId, error));
        } catch (RuntimeException error) {
            replyFailed(guildId, error);
        }
    }

    private static void replyFailed(long guildId, Throwable error) {
        LOGGER.warn("Failed to send /configure response for guild {}", guildId, error);
    }

    private static void replyFailed(Throwable error) {
        LOGGER.warn("Failed to send /configure validation response", error);
    }
}
