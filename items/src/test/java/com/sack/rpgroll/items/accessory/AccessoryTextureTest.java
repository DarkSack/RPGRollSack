package com.sack.rpgroll.items.accessory;

import com.sack.rpgroll.items.core.ItemDefinition;
import com.sack.rpgroll.items.core.ItemFactory;
import com.sack.rpgroll.items.core.ItemManager;
import com.sack.rpgroll.items.instance.ItemInstanceService;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;

class AccessoryTextureTest {

    @TempDir Path folder;

    @Test
    void joinAndHeldRefreshOnlyAmuletsAndWriteBackOnlyChangedStacks() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(folder.toFile());
        ItemManager manager = mock(ItemManager.class);
        ItemFactory factory = mock(ItemFactory.class);
        ItemInstanceService instances = mock(ItemInstanceService.class);
        ItemDefinition amulet = mock(ItemDefinition.class);
        ItemDefinition ordinary = mock(ItemDefinition.class);
        ItemStack head = mock(ItemStack.class);
        ItemStack other = mock(ItemStack.class);
        when(instances.getId(head)).thenReturn(Optional.of("medallon"));
        when(instances.getId(other)).thenReturn(Optional.of("otro"));
        when(manager.get("medallon")).thenReturn(Optional.of(amulet));
        when(manager.get("otro")).thenReturn(Optional.of(ordinary));
        when(amulet.customData()).thenReturn(Map.of("accessory", "amulet"));
        when(ordinary.customData()).thenReturn(Map.of());
        when(factory.refreshSkullTexture(head, amulet)).thenReturn(true, false);
        Player player = mock(Player.class);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getSize()).thenReturn(3);
        when(inventory.getItem(0)).thenReturn(head);
        when(inventory.getItem(1)).thenReturn(other);
        AccessoryService service = new AccessoryService(plugin, manager, instances,
                null, factory);

        service.onJoin(new PlayerJoinEvent(player, (net.kyori.adventure.text.Component) null));
        service.onHeld(new PlayerItemHeldEvent(player, 1, 0));

        verify(factory, times(2)).refreshSkullTexture(head, amulet);
        verifyNoMoreInteractions(factory);
        verify(inventory).setItem(0, head);
        verify(inventory, never()).setItem(eq(1), any());
        verify(inventory, never()).setItem(eq(2), any());
    }
}
