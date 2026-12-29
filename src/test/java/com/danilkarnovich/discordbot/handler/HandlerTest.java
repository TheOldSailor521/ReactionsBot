package com.danilkarnovich.discordbot.handler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.settings.*;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.exceptions.PermissionException;
import net.dv8tion.jda.api.interactions.InteractionHook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandlerTest {
    @TempDir
    Path temp;

    @Test
    void filtersMessagesAndUsesGuildReaction() throws Exception {
        var manager = new GuildSettingsManager(temp.resolve("settings.json"));
        var settings = GuildSettings.parse("👍");
        manager.save(1, settings);
        var handler = new MessageHandler(manager);
        var event = mock(MessageReceivedEvent.class, RETURNS_DEEP_STUBS);
        handler.onMessageReceived(event);
        verify(event, never()).getAuthor();
        when(event.isFromGuild()).thenReturn(true);
        when(event.getAuthor().isBot()).thenReturn(true);
        handler.onMessageReceived(event);
        verify(event, never()).getMessage();
        when(event.getAuthor().isBot()).thenReturn(false);
        when(event.getGuild().getIdLong()).thenReturn(1L);
        handler.onMessageReceived(event);
        var message = event.getMessage();
        verify(message).addReaction(settings.reaction());
        doThrow(new PermissionException("Missing permission")).when(message).addReaction(settings.reaction());
        assertDoesNotThrow(() -> handler.onMessageReceived(event));
    }

    @Test
    void checksPermissionsAndInputBeforeSaving() {
        var manager = mock(GuildSettingsManager.class);
        var handler = new CommandHandler(manager);
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        handler.onSlashCommandInteraction(event);
        verify(event).reply(contains("Manage Server"));
        when(event.getMember().hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
        when(event.getOption(eq("reaction"), eq(""), any())).thenReturn("bad");
        handler.onSlashCommandInteraction(event);
        verify(event).reply(contains("Unicode emoji"));
        verify(event, never()).deferReply();
        verifyNoInteractions(manager);
    }

    @Test
    void savesInArrivalOrderWhenDiscordAcknowledgesSecondCommandFirst() {
        var file = temp.resolve("settings.json");
        var manager = new GuildSettingsManager(file);
        var handler = new CommandHandler(manager);
        var first = new CompletableFuture<InteractionHook>();
        var second = new CompletableFuture<InteractionHook>();
        var firstHook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var secondHook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        handler.onSlashCommandInteraction(command("👍", first));
        handler.onSlashCommandInteraction(command("❤️", second));

        second.complete(secondHook);
        assertEquals(GuildSettings.parse("🤡"), manager.getSettings(1));
        first.complete(firstHook);
        verify(secondHook, timeout(5000)).editOriginal("Successfully configured");
        verify(firstHook).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("❤️"), new GuildSettingsManager(file).getSettings(1));
    }

    @Test
    void failedAcknowledgmentDoesNotBlockNextCommand() {
        var manager = new GuildSettingsManager(temp.resolve("settings.json"));
        var handler = new CommandHandler(manager);
        var first = new CompletableFuture<InteractionHook>();
        var hook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        handler.onSlashCommandInteraction(command("👍", first));
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(hook)));
        first.completeExceptionally(new IllegalStateException("Acknowledgment failed"));
        verify(hook, timeout(5000)).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("❤️"), manager.getSettings(1));
    }

    private SlashCommandInteractionEvent command(String emoji, CompletableFuture<InteractionHook> acknowledgment) {
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getGuild().getIdLong()).thenReturn(1L);
        when(event.getMember().hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
        when(event.getOption(eq("reaction"), eq(""), any())).thenReturn(emoji);
        when(event.deferReply().submit()).thenReturn(acknowledgment);
        return event;
    }
}
