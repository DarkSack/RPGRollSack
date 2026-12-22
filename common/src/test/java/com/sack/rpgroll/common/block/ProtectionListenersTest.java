package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Quien protege zonas sin conocer {@link BlockPermissionEvent} tiene que poder vetar igual. */
class ProtectionListenersTest {

    private static final Consumer<Event> VETO = event -> ((Cancellable) event).setCancelled(true);

    private final List<Runnable> cleanup = new ArrayList<>();

    /** Un listener de RPGRoll que no está en la lista de los que solo vetan. */
    private static final class OwnListener implements Listener {
    }

    @AfterEach
    void unregister() {
        cleanup.forEach(Runnable::run);
    }

    @Test
    void otherProtectionPluginsStillVeto() {
        register("Lands", mock(Listener.class), EventPriority.LOWEST, VETO);

        assertFalse(canPlace());
        assertFalse(canBreak());
    }

    @Test
    void listenersThatOnlyRecordAreNotCalled() {
        register("Jobs", mock(Listener.class), EventPriority.MONITOR, event -> {
            throw new AssertionError("una consulta no es una rotura");
        });

        assertTrue(canPlace());
        assertTrue(canBreak());
    }

    @Test
    void ourOtherListenersAreNotCalled() {
        register("RPGRoll-Items", new OwnListener(), EventPriority.HIGH, VETO);

        assertTrue(canPlace());
        assertTrue(canBreak());
    }

    @Test
    void providersAskedByApiAreNotAskedTwice() {
        register("WorldGuard", mock(Listener.class), EventPriority.NORMAL, VETO);

        assertTrue(canPlace());
        assertTrue(canBreak());
    }

    @Test
    void pluginsThatAnswerThePermissionEventAreNotAskedTwice() {
        Plugin plugin = register("Nuevo", mock(Listener.class), EventPriority.NORMAL, VETO);
        add(BlockPermissionEvent.getHandlerList(), new RegisteredListener(mock(Listener.class), (l, e) -> {
        }, EventPriority.NORMAL, plugin, true));

        assertTrue(canPlace());
        assertTrue(canBreak());
    }

    @Test
    void aBrokenListenerDoesNotStopTheOthers() {
        register("Roto", mock(Listener.class), EventPriority.LOWEST, event -> {
            throw new IllegalStateException("roto");
        });
        register("Lands", mock(Listener.class), EventPriority.HIGH, VETO);

        assertFalse(canPlace());
        assertFalse(canBreak());
    }

    @Test
    void theProbeIsNotARealBreakAndIsMarkedAsATest() {
        List<Class<?>> seen = new ArrayList<>();
        register("Piedras", mock(Listener.class), EventPriority.HIGHEST, event -> {
            assertTrue(Protection.testing());
            seen.add(event.getClass());
        });

        assertTrue(canBreak());
        assertEquals(1, seen.size());
        assertNotEquals(BlockBreakEvent.class, seen.getFirst());
        assertFalse(Protection.testing());
    }

    /** Si un módulo renombra su listener, la Lib dejaría de preguntarle sin que nada fallara. */
    @Test
    void ourGuardsExistInTheirModules() {
        for (String guard : ProtectionListeners.OWN_GUARDS) {
            String module = guard.split("\\.")[3];
            assertTrue(Files.exists(Path.of("..", module, "src/main/java", guard.replace('.', '/') + ".java")), guard);
        }
    }

    private Plugin register(String name, Listener listener, EventPriority priority, Consumer<Event> action) {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn(name);
        when(plugin.isEnabled()).thenReturn(true);
        for (HandlerList handlers : List.of(BlockPlaceEvent.getHandlerList(), BlockBreakEvent.getHandlerList())) {
            add(handlers, new RegisteredListener(listener, (l, event) -> action.accept(event), priority, plugin, true));
        }
        return plugin;
    }

    private void add(HandlerList handlers, RegisteredListener listener) {
        handlers.register(listener);
        cleanup.add(() -> handlers.unregister(listener));
    }

    private static boolean canPlace() {
        ItemStack item = mock(ItemStack.class);
        Material type = mock(Material.class);
        when(item.getType()).thenReturn(type);
        return ask((player, block) -> Protection.canPlace(player, List.of(block), item));
    }

    private static boolean canBreak() {
        return ask(Protection::canBreak);
    }

    private static boolean ask(java.util.function.BiPredicate<Player, Block> question) {
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            bukkit.when(Bukkit::getLogger).thenReturn(java.util.logging.Logger.getAnonymousLogger());
            Block block = mock(Block.class);
            when(block.getType()).thenReturn(Material.STONE);
            return question.test(mock(Player.class), block);
        }
    }
}
