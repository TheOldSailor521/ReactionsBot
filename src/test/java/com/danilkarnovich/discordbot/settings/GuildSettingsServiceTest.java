package com.danilkarnovich.discordbot.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.danilkarnovich.discordbot.repository.GuildSettingsRepository;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuildSettingsServiceTest {
    @Test
    void usesDefaultReactionForUnknownGuild() {
        var service = new GuildSettingsService(mock(GuildSettingsRepository.class));
        assertEquals("🤡", service.getSettings(42).reaction().getName());
    }

    @Test
    void cachesSuccessfulWritesWithoutReloading() throws IOException {
        var repository = mock(GuildSettingsRepository.class);
        var service = new GuildSettingsService(repository);
        var updated = GuildSettings.parse("❤️");

        service.save(42, updated);

        assertEquals(updated, service.getSettings(42));
        verify(repository).findAll();
        verify(repository).save(42, updated);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void failsToStartIfSettingsCannotBeLoaded() throws IOException {
        var repository = mock(GuildSettingsRepository.class);
        var failure = new IOException("Read failed");
        when(repository.findAll()).thenThrow(failure);

        var error = assertThrows(IllegalStateException.class, () -> new GuildSettingsService(repository));
        assertSame(failure, error.getCause());
    }

    @Test
    void loadsOnceAndKeepsCachedSettingsWhenRepositoryFails() throws IOException {
        var repository = mock(GuildSettingsRepository.class);
        var previous = GuildSettings.parse("👍");
        var updated = GuildSettings.parse("❤️");
        when(repository.findAll()).thenReturn(Map.of(42L, previous));
        doThrow(new IOException("Write failed")).when(repository).save(42, updated);

        var service = new GuildSettingsService(repository);
        assertEquals(previous, service.getSettings(42));
        assertThrows(IOException.class, () -> service.save(42, updated));
        assertEquals(previous, service.getSettings(42));
        verify(repository).findAll();
        verify(repository).save(42, updated);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsInvalidGuildIdsBeforeWriting(long id) throws IOException {
        var repository = mock(GuildSettingsRepository.class);
        var service = new GuildSettingsService(repository);

        assertThrows(IllegalArgumentException.class, () -> service.save(id, GuildSettings.parse("👍")));
        verify(repository, never()).save(anyLong(), any());
    }
}
