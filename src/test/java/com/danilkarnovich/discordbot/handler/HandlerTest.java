package com.danilkarnovich.discordbot.handler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.database.DatabaseInitializer;
import com.danilkarnovich.discordbot.repository.SqliteGuildSettingsRepository;
import com.danilkarnovich.discordbot.settings.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.exceptions.PermissionException;
import net.dv8tion.jda.api.interactions.InteractionHook;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class HandlerTest {
    @TempDir
    Path temp;

    private GuildSettingsService openSettings() {
        return new GuildSettingsService(
                new SqliteGuildSettingsRepository(DatabaseInitializer.initialize(temp.resolve("settings.db"))));
    }

    @Test
    void filtersMessagesAndUsesGuildReaction() throws Exception {
        var service = openSettings();
        var settings = GuildSettings.parse("👍");
        service.save(1, settings);
        var handler = new MessageHandler(service);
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
    void failedReactionDoesNotPreventReactingToTheNextMessage() {
        var service = openSettings();
        var handler = new MessageHandler(service);
        var event = mock(MessageReceivedEvent.class, RETURNS_DEEP_STUBS);
        when(event.isFromGuild()).thenReturn(true);
        when(event.getGuild().getIdLong()).thenReturn(1L);
        var message = event.getMessage();
        var emoji = service.getSettings(1).reaction();
        var action = message.addReaction(emoji);
        ArgumentCaptor<Consumer<Throwable>> failure = ArgumentCaptor.captor();

        handler.onMessageReceived(event);
        verify(action).queue(any(), failure.capture());
        failure.getValue().accept(new IOException("Discord request failed"));
        verify(message).getId();

        var next = mock(MessageReceivedEvent.class, RETURNS_DEEP_STUBS);
        when(next.isFromGuild()).thenReturn(true);
        when(next.getGuild().getIdLong()).thenReturn(1L);
        handler.onMessageReceived(next);
        verify(next.getMessage()).addReaction(emoji);
    }

    @Test
    void configureRequiresManageServerAndOneReactionString() {
        var command = CommandHandler.configureCommand();
        assertEquals("configure", command.getName());
        assertEquals(
                Permission.MANAGE_SERVER.getRawValue(),
                command.getDefaultPermissions().getPermissionsRaw());
        assertEquals(1, command.getOptions().size());
        var option = command.getOptions().getFirst();
        assertEquals("reaction", option.getName());
        assertEquals(OptionType.STRING, option.getType());
        assertTrue(option.isRequired());
    }

    @Test
    void ignoresOtherCommands() {
        var service = mock(GuildSettingsService.class);
        var event = mock(SlashCommandInteractionEvent.class);
        when(event.getName()).thenReturn("help");

        new CommandHandler(service).onSlashCommandInteraction(event);

        verify(event).getName();
        verifyNoMoreInteractions(event);
        verifyNoInteractions(service);
    }

    @Test
    void rejectsConfigureOutsideGuild() {
        var service = mock(GuildSettingsService.class);
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getGuild()).thenReturn(null);

        new CommandHandler(service).onSlashCommandInteraction(event);

        verify(event).reply(contains("only available in a server"));
        verify(event, never()).deferReply();
        verifyNoInteractions(service);
    }

    @Test
    void failedValidationReplyDoesNotStartSaving() {
        var service = mock(GuildSettingsService.class);
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getMember()).thenReturn(null);
        when(event.reply(anyString())).thenThrow(new IllegalStateException("Cannot reply"));

        new CommandHandler(service).onSlashCommandInteraction(event);

        verify(event).reply(contains("Manage Server"));
        verify(event, never()).deferReply();
        verifyNoInteractions(service);
    }

    @Test
    void rejectsConfigureWithoutMember() {
        var service = mock(GuildSettingsService.class);
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getMember()).thenReturn(null);

        new CommandHandler(service).onSlashCommandInteraction(event);

        verify(event).reply(contains("Manage Server"));
        verify(event, never()).deferReply();
        verifyNoInteractions(service);
    }

    @Test
    void failedReplyKeepsSavedReactionAndAllowsNextCommand() {
        var handler = new CommandHandler(openSettings());
        var hook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var reply = hook.editOriginal("Successfully configured");
        ArgumentCaptor<Consumer<Throwable>> failure = ArgumentCaptor.captor();

        handler.onSlashCommandInteraction(command("👍", CompletableFuture.completedFuture(hook)));
        verify(reply, timeout(5000)).queue(isNull(), failure.capture());
        failure.getValue().accept(new IOException("Discord reply failed"));
        assertEquals(GuildSettings.parse("👍"), openSettings().getSettings(1));

        var next = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(next)));
        verify(next, timeout(5000)).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(1));
    }

    @Test
    void reportsSaveFailureToDiscord() throws IOException {
        var service = mock(GuildSettingsService.class);
        doThrow(new IOException("Disk full")).when(service).save(1, GuildSettings.parse("👍"));
        var hook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        new CommandHandler(service).onSlashCommandInteraction(command("👍", CompletableFuture.completedFuture(hook)));
        verify(hook, timeout(5000)).editOriginal("Could not save settings. Please try again later.");
        verify(hook, never()).editOriginal("Successfully configured");
    }

    @Test
    void checksPermissionsAndInputBeforeSaving() {
        var service = mock(GuildSettingsService.class);
        var handler = new CommandHandler(service);
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        handler.onSlashCommandInteraction(event);
        verify(event).reply(contains("Manage Server"));
        when(event.getMember().hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
        when(event.getOption(eq("reaction"), eq(""), any())).thenReturn("bad");
        handler.onSlashCommandInteraction(event);
        verify(event).reply(contains("Unicode emoji"));
        verify(event, never()).deferReply();
        verifyNoInteractions(service);
    }

    @Test
    void savesInArrivalOrderWhenDiscordAcknowledgesSecondCommandFirst() {
        var service = openSettings();
        var handler = new CommandHandler(service);
        var first = new CompletableFuture<InteractionHook>();
        var second = new CompletableFuture<InteractionHook>();
        var firstHook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var secondHook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        handler.onSlashCommandInteraction(command("👍", first));
        handler.onSlashCommandInteraction(command("❤️", second));

        second.complete(secondHook);
        assertEquals(GuildSettings.parse("🤡"), service.getSettings(1));
        first.complete(firstHook);
        verify(secondHook, timeout(5000)).editOriginal("Successfully configured");
        verify(firstHook).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("❤️"), openSettings().getSettings(1));
    }

    @Test
    void failedAcknowledgmentDoesNotBlockNextCommand() {
        var service = openSettings();
        var handler = new CommandHandler(service);
        var first = new CompletableFuture<InteractionHook>();
        var hook = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        handler.onSlashCommandInteraction(command("👍", first));
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(hook)));
        first.completeExceptionally(new IllegalStateException("Acknowledgment failed"));
        verify(hook, timeout(5000)).editOriginal("Successfully configured");
        assertEquals(GuildSettings.parse("❤️"), service.getSettings(1));
    }

    @Test
    void pendingAcknowledgmentBlocksOnlyItsOwnGuild() {
        var service = openSettings();
        var handler = new CommandHandler(service);
        var pending = new CompletableFuture<InteractionHook>();
        var first = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var next = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var other = mock(InteractionHook.class, RETURNS_DEEP_STUBS);

        handler.onSlashCommandInteraction(command(1, "👍", pending));
        handler.onSlashCommandInteraction(command(1, "❤️", CompletableFuture.completedFuture(next)));
        handler.onSlashCommandInteraction(command(2, "🔥", CompletableFuture.completedFuture(other)));

        verify(other, timeout(5000)).editOriginal("Successfully configured");
        verifyNoInteractions(next);
        assertEquals(GuildSettings.parse("🤡"), service.getSettings(1));
        assertEquals(GuildSettings.parse("🔥"), service.getSettings(2));

        pending.complete(first);
        verify(next, timeout(5000)).editOriginal("Successfully configured");
        verify(first).editOriginal("Successfully configured");
        var restarted = openSettings();
        assertEquals(GuildSettings.parse("❤️"), restarted.getSettings(1));
        assertEquals(GuildSettings.parse("🔥"), restarted.getSettings(2));
    }

    @Test
    void synchronousAcknowledgmentFailureSkipsSaveAndAllowsNextCommand() throws IOException {
        var service = mock(GuildSettingsService.class);
        var handler = new CommandHandler(service);
        var event = command("👍", new CompletableFuture<>());
        when(event.deferReply().submit()).thenThrow(new IllegalStateException("Cannot acknowledge"));
        var next = mock(InteractionHook.class, RETURNS_DEEP_STUBS);

        handler.onSlashCommandInteraction(event);
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(next)));

        verify(next, timeout(5000)).editOriginal("Successfully configured");
        verify(service).save(1, GuildSettings.parse("❤️"));
        verifyNoMoreInteractions(service);
    }

    @Test
    void synchronousReplyFailureDoesNotRetrySaveOrBlockQueuedCommand() throws IOException {
        var service = mock(GuildSettingsService.class);
        var handler = new CommandHandler(service);
        var pending = new CompletableFuture<InteractionHook>();
        var first = mock(InteractionHook.class);
        when(first.editOriginal("Successfully configured")).thenThrow(new IllegalStateException("Cannot reply"));
        var next = mock(InteractionHook.class, RETURNS_DEEP_STUBS);

        handler.onSlashCommandInteraction(command("👍", pending));
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(next)));
        pending.complete(first);

        verify(next, timeout(5000)).editOriginal("Successfully configured");
        verify(first).editOriginal("Successfully configured");
        verifyNoMoreInteractions(first);
        verify(service).save(1, GuildSettings.parse("👍"));
        verify(service).save(1, GuildSettings.parse("❤️"));
        verifyNoMoreInteractions(service);
    }

    @Test
    void unexpectedSaveExceptionDoesNotBlockQueuedCommand() throws IOException {
        var service = mock(GuildSettingsService.class);
        var handler = new CommandHandler(service);
        var pending = new CompletableFuture<InteractionHook>();
        var first = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        var next = mock(InteractionHook.class, RETURNS_DEEP_STUBS);
        doThrow(new IllegalStateException("Unexpected failure")).when(service).save(1, GuildSettings.parse("👍"));

        handler.onSlashCommandInteraction(command("👍", pending));
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(next)));
        pending.complete(first);

        verify(next, timeout(5000)).editOriginal("Successfully configured");
        verify(first).editOriginal("Could not save settings. Please try again later.");
        verify(first, never()).editOriginal("Successfully configured");
        var order = inOrder(service);
        order.verify(service).save(1, GuildSettings.parse("👍"));
        order.verify(service).save(1, GuildSettings.parse("❤️"));
    }

    @Test
    void cancelledMiddleCommandIsSkippedWithoutLosingEarlierOrLaterSaves() throws IOException {
        var service = mock(GuildSettingsService.class);
        var handler = new CommandHandler(service);
        var pending = new CompletableFuture<InteractionHook>();
        var cancelled = new CompletableFuture<InteractionHook>();
        var last = mock(InteractionHook.class, RETURNS_DEEP_STUBS);

        handler.onSlashCommandInteraction(command("👍", pending));
        handler.onSlashCommandInteraction(command("🔥", cancelled));
        handler.onSlashCommandInteraction(command("❤️", CompletableFuture.completedFuture(last)));
        cancelled.cancel(false);
        pending.complete(mock(InteractionHook.class, RETURNS_DEEP_STUBS));

        verify(last, timeout(5000)).editOriginal("Successfully configured");
        var order = inOrder(service);
        order.verify(service).save(1, GuildSettings.parse("👍"));
        order.verify(service).save(1, GuildSettings.parse("❤️"));
        verifyNoMoreInteractions(service);
    }

    private SlashCommandInteractionEvent command(String emoji, CompletableFuture<InteractionHook> acknowledgment) {
        return command(1, emoji, acknowledgment);
    }

    private SlashCommandInteractionEvent command(
            long guildId, String emoji, CompletableFuture<InteractionHook> acknowledgment) {
        var event = mock(SlashCommandInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getName()).thenReturn("configure");
        when(event.getGuild().getIdLong()).thenReturn(guildId);
        when(event.getMember().hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
        when(event.getOption(eq("reaction"), eq(""), any())).thenReturn(emoji);
        when(event.deferReply().submit()).thenReturn(acknowledgment);
        return event;
    }
}
