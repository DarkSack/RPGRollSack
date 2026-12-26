package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FlowMeterTest {
    final LangManager lang = mock(LangManager.class);
    final ChunkIndex index = new ChunkIndex();
    final DeviceGrid items = new DeviceGrid(Pipes::part, Pipes::closed);
    final DeviceGrid wires = new DeviceGrid(Signals::part);
    boolean powered;
    final Signals signals = new Signals(wires, p -> powered && p.equals(at(0, 0, 0)));
    final List<Device> opened = new ArrayList<>();
    final Player p = mock(Player.class);
    final FlowMeter meter = new FlowMeter(lang, List.of(items), index, (who, d) -> opened.add(d), signals);

    private Device put(DeviceType t, int x) {
        Device d = device(t, x, 0, 0);
        index.put(d);
        items.activate(d);
        wires.activate(d);
        return d;
    }

    private PlayerInteractEvent click(Device d, boolean permitted) {
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(item.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(UtilitiesItems.ID_KEY, PersistentDataType.STRING)).thenReturn(FlowMeter.ID);
        World w = mock(World.class);
        when(w.getName()).thenReturn("w");
        Block b = mock(Block.class);
        BlockPos at = d.pos;
        when(b.getWorld()).thenReturn(w);
        when(b.getX()).thenReturn(at.x());
        when(b.getY()).thenReturn(at.y());
        when(b.getZ()).thenReturn(at.z());
        when(p.hasPermission(FlowMeter.PERM)).thenReturn(permitted);
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getItem()).thenReturn(item);
        when(e.getClickedBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(p);
        meter.onInteract(e);
        return e;
    }

    @Test void aSignalCableSaysIfItIsOnAndWhereFrom() {
        put(SIGNAL, 0);
        Device d = put(SIGNAL, 1);
        verify(click(d, true)).setCancelled(true);
        verify(lang).send(p, "pipe.signal_off");
        powered = true;
        for (int i = 0; i < 10; i++) signals.tick();
        click(d, true);
        verify(lang).send(p, "pipe.signal_on", "x", 0, "y", 0, "z", 0);
        assertEquals(List.of(), opened);
    }

    @Test void withoutPermissionItSaysNothing() {
        powered = true;
        Device d = put(SIGNAL, 0);
        signals.tick();
        verify(click(d, false)).setCancelled(true);
        verify(lang).send(p, "pipe.no_permission");
        verifyNoMoreInteractions(lang);
    }

    @Test void theRestOpensItsMenu() {
        Device d = put(BRIDGE, 0);
        click(d, true);
        assertEquals(List.of(d), opened);
    }

    /** Un cofre nuestro pegado detrás de un puente no toca ninguna red, pero el puente sí se ve. */
    @Test void whatIsRightBehindABridgeOpensItToo() {
        Device box = put(new Box(9), 0);
        Device bridge = device(BRIDGE, 1, 0, 0);
        com.sack.rpgroll.utilities.world.Front.set(bridge, 2);
        index.put(bridge);
        items.activate(bridge);
        click(box, true);
        assertEquals(List.of(box), opened);
    }

    @Test void everyTextExists() {
        for (String l : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + l + ".yml"));
            for (String k : List.of("signal_on", "signal_off")) assertTrue(y.isString("pipe." + k), l + " " + k);
        }
    }
}
