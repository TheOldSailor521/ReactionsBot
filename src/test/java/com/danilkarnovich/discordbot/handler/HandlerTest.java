package com.danilkarnovich.discordbot.handler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.settings.*;
import java.nio.file.Path;
import java.util.function.Consumer;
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
    void savesAfterAcknowledgment() {
        var manager = new GuildSettingsManager(temp.resolve("settings.json"));
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getGuild().getIdLong()).thenReturn(1L);
        when(event.getMember().hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
        when(event.getOption(eq("reaction"), eq(""), any())).thenReturn("👍");
        var hook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var reply = event.deferReply();
        doAnswer(call -> {
                    assertEquals(GuildSettings.parse("🤡"), manager.getSettings(1));
                    call.<Consumer<InteractionHook>>getArgument(0).accept(hook);
                    return null;
                })
                .when(reply)
                .queue(any(), any());
        new CommandHandler(manager).onSlashCommandInteraction(event);
        verify(hook, timeout(5000)).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("👍"), manager.getSettings(1));
    }
}
