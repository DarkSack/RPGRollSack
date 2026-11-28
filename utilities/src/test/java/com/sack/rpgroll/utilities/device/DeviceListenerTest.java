package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.event.DevicePlaceEvent;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeviceListenerTest {
    @Test void cancelledDevicePlaceEventCancelsTheBlockPlace() {
        DeviceService service = mock(DeviceService.class);
        UtilitiesItems items = mock(UtilitiesItems.class);
        UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
        DeviceType type = mock(DeviceType.class);
        when(type.id()).thenReturn("furnace");
        ItemStack stack = mock(ItemStack.class);
        when(items.idOf(stack)).thenReturn(Optional.of("furnace"));
        when(registry.get("furnace")).thenReturn(Optional.of(type));
        World w = mock(World.class);
        when(w.getName()).thenReturn("w");
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(w);
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.hasPermission(anyString())).thenReturn(true);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(stack);
        when(e.getPlayer()).thenReturn(p);
        when(e.getBlockPlaced()).thenReturn(block);
        var listener = new DeviceListener(service, new ChunkIndex(), items, registry,
                new PlacementRules(50, 16, Set.of()), mock(TrustRepository.class), mock(LangManager.class), null,
                ev -> ((DevicePlaceEvent) ev).setCancelled(true));

        listener.onPlace(e);

        verify(e).setCancelled(true);
        verify(service, never()).place(any(), any(), any(), any());
    }
}
