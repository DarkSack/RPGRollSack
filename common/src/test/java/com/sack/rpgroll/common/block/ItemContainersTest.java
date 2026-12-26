package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class ItemContainersTest {

    private final Block cell = mock(Block.class);
    private final ItemContainer drawer = mock(ItemContainer.class);
    private final List<LogRecord> logged = new ArrayList<>();

    @SafeVarargs
    private Optional<ItemContainer> find(ItemContainers... sources) {
        return find(1, sources);
    }

    @SafeVarargs
    private Optional<ItemContainer> find(int times, ItemContainers... sources) {
        List<RegisteredServiceProvider<ItemContainers>> all = new ArrayList<>();
        for (int i = 0; i < sources.length; i++) {
            Plugin plugin = mock(Plugin.class);
            when(plugin.getName()).thenReturn("Plugin" + i);
            all.add(new RegisteredServiceProvider<>(ItemContainers.class, sources[i], ServicePriority.Normal, plugin));
        }
        ServicesManager services = mock(ServicesManager.class);
        when(services.getRegistrations(ItemContainers.class)).thenReturn(all);
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override public void publish(LogRecord r) { logged.add(r); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServicesManager).thenReturn(services);
            bukkit.when(Bukkit::getLogger).thenReturn(log);
            Optional<ItemContainer> last = Optional.empty();
            for (int i = 0; i < times; i++) last = ItemContainers.find(cell);
            return last;
        }
    }

    @Test
    void theFirstThatHasItAnswers() {
        assertSame(drawer, find(c -> Optional.empty(), c -> Optional.of(drawer)).orElseThrow());
        assertTrue(find(c -> Optional.empty()).isEmpty());
        assertTrue(find().isEmpty());
        assertTrue(logged.isEmpty());
    }

    @Test
    void oneThatFailsIsSkippedAndLoggedOnce() {
        ItemContainers broken = c -> { throw new IllegalStateException("roto"); };
        assertSame(drawer, find(3, broken, c -> Optional.of(drawer)).orElseThrow());
        assertEquals(1, logged.size());
        assertTrue(logged.getFirst().getMessage().contains("Plugin0"));
    }

    @Test
    void oneBuiltForAnotherVersionIsSkippedToo() {
        ItemContainers old = c -> { throw new NoSuchMethodError("cells"); };
        assertSame(drawer, find(old, c -> Optional.of(drawer)).orElseThrow());
    }
}
