package com.sack.rpgroll.enchantments.station;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.listener.GUIListener;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.UUID;
import java.util.function.Consumer;

import static org.mockito.Mockito.*;

class DisenchanterRefreshTest {

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void refreshesOnlyWhenShardsChangeAndStopsWhenTheMenuCloses() {
        Player player = mock(Player.class);
        Inventory inventory = mock(Inventory.class);
        InventoryView view = mock(InventoryView.class);
        LangManager lang = mock(LangManager.class);
        Disenchanter disenchanter = mock(Disenchanter.class);
        JavaPlugin plugin = mock(JavaPlugin.class);
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        BukkitTask task = mock(BukkitTask.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(player.getOpenInventory()).thenReturn(view);
        when(view.getTopInventory()).thenReturn(inventory);
        when(lang.component("station.disenchanter.title")).thenReturn(Component.text("Desencantador"));
        ArgumentCaptor<Consumer<BukkitTask>> tick = ArgumentCaptor.forClass((Class) Consumer.class);

        try (var bukkit = mockStatic(Bukkit.class); var plugins = mockStatic(JavaPlugin.class)) {
            bukkit.when(() -> Bukkit.createInventory(isNull(), eq(45), any(Component.class))).thenReturn(inventory);
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            plugins.when(() -> JavaPlugin.getProvidingPlugin(DisenchanterGUI.class)).thenReturn(plugin);
            DisenchanterGUI gui = spy(new DisenchanterGUI(player, disenchanter, lang));
            doNothing().when(gui).build();
            gui.open();
            verify(scheduler).runTaskTimer(eq(plugin), tick.capture(), eq(20L), eq(20L));

            tick.getValue().accept(task);
            verify(gui, times(1)).build();
            when(disenchanter.countShards(player)).thenReturn(3);
            tick.getValue().accept(task);
            verify(gui, times(2)).build();

            when(view.getTopInventory()).thenReturn(mock(Inventory.class));
            tick.getValue().accept(task);
            verify(task).cancel();
            verify(gui, times(2)).build();

            when(player.isOnline()).thenReturn(false);
            tick.getValue().accept(task);
            verify(task, times(2)).cancel();
        } finally {
            GUIListener.unregisterGUI(player);
        }
    }
}
