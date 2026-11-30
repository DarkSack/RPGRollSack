package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EnergyMeterTest {
    record Kind(EnergySpec spec) implements DeviceType {
        @Override public String id() { return "test"; }
        @Override public int tier() { return 1; }
        @Override public Material carrier() { return null; }
        @Override public EnergySpec energy() { return spec; }
    }

    LangManager lang = mock(LangManager.class);
    ChunkIndex index = new ChunkIndex();
    EnergyService energy = new EnergyService(EnergyConfig.DEFAULTS);
    EnergyMeter meter = new EnergyMeter(lang, energy, index, () -> mock(ItemStack.class));
    Player p = mock(Player.class);

    Device put(EnergySpec spec, int x, long stored) {
        Device d = new Device(UUID.randomUUID(), new Kind(spec), new BlockPos("w", x, 0, 0), UUID.randomUUID(),
                "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        if (stored > 0) d.data.put("energy", Long.toString(stored));
        index.put(d);
        energy.onActivate(d);
        return d;
    }

    @Test void meterShowsNetworkTotals() {
        Device prod = put(new EnergySpec(1000, 0, 10, EnergyRole.PRODUCER, 0), 0, 300);
        Device cable = put(new EnergySpec(0, 100, 100, EnergyRole.CABLE, 0), 1, 0);
        put(new EnergySpec(2000, 10, 0, EnergyRole.CONSUMER, 0), 2, 200);

        assertTrue(meter.show(p, cable.pos));
        verify(lang).send(eq(p), eq("energy.meter.network"), eq("id"), any(), eq("nodes"), eq(2),
                eq("stored"), eq("500"), eq("capacity"), eq("3,000"), eq("moved"), eq("0"), eq("throughput"), eq("100"));
        verify(lang, never()).send(eq(p), eq("energy.meter.device"), any(Object[].class));

        assertTrue(meter.show(p, prod.pos)); // un dispositivo: además su carga y su rol
        verify(lang).send(eq(p), eq("energy.meter.device"), eq("type"), any(), eq("stored"), eq("300"),
                eq("capacity"), eq("1,000"), eq("role"), any());
    }

    @Test void nothingToShowOnAPlainBlock() {
        assertFalse(meter.show(p, new BlockPos("w", 9, 9, 9)));
        put(null, 5, 0); // dispositivo sin energía
        assertFalse(meter.show(p, new BlockPos("w", 5, 0, 0)));
    }

    private PlayerInteractEvent click(Device d, boolean permitted) {
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(item.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(com.sack.rpgroll.utilities.registry.UtilitiesItems.ID_KEY, PersistentDataType.STRING)).thenReturn(EnergyMeter.ID);
        Block b = mock(Block.class);
        var w = mock(org.bukkit.World.class);
        when(w.getName()).thenReturn("w");
        when(b.getWorld()).thenReturn(w);
        when(b.getX()).thenReturn(d.pos.x());
        when(b.getY()).thenReturn(d.pos.y());
        when(b.getZ()).thenReturn(d.pos.z());
        when(p.hasPermission("rpgutilities.energy.use")).thenReturn(permitted);
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getItem()).thenReturn(item);
        when(e.getClickedBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(p);
        return e;
    }

    @Test void clickingADeviceWithTheMeterShowsAndCancelsOnlyWithPermission() {
        Device d = put(new EnergySpec(1000, 0, 10, EnergyRole.PRODUCER, 0), 0, 1);

        PlayerInteractEvent denied = click(d, false);
        meter.onInteract(denied);
        verify(denied).setCancelled(true); // ni menú ni nada: el medidor manda
        verify(lang).send(p, "energy.meter.no_permission");

        PlayerInteractEvent ok = click(d, true);
        meter.onInteract(ok);
        verify(ok).setCancelled(true);
        verify(lang).send(eq(p), eq("energy.meter.device"), any(Object[].class));
    }
}
