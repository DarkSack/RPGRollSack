package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.index.WirelessReach.Why;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class WirelessItemTest {
    private final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() == Component.class ? Component.text(i.getArguments()[0].toString()) : null);
    private final Map<NamespacedKey, String> data = new HashMap<>();
    private final ItemStack item = mock(ItemStack.class);
    private final ChunkIndex index = new ChunkIndex();
    private final WirelessReach reach = mock(WirelessReach.class);
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final List<WirelessItem.Bound> opened = new ArrayList<>();
    private boolean may = true;
    private final WirelessItem wireless = new WirelessItem(new UtilitiesItems(lang), lang, index, new TerminalAccess((p, d) -> may, (p, at) -> true, index), reach,
            () -> item, id -> "rpgroll_utilities:" + id, "terminal_wireless"::equals, b -> b.getType() == Material.CHEST, (p, to) -> opened.add(to));
    private final Device terminal = device(TerminalAccessTest.TERMINAL, 1);

    private Device device(com.sack.rpgroll.utilities.api.DeviceType t, int x) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("mundo con espacios", x, 64, -3), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, new FakeStacks()));
        index.put(d);
        return d;
    }

    @BeforeEach void ready() {
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), eq(PersistentDataType.STRING), any());
        when(pdc.get(any(), eq(PersistentDataType.STRING))).thenAnswer(i -> data.get(i.<NamespacedKey>getArgument(0)));
        ItemMeta meta = mock(ItemMeta.class);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(item.getItemMeta()).thenReturn(meta);
        when(item.hasItemMeta()).thenReturn(true);
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(world.getName()).thenReturn("mundo con espacios");
        wireless.create("terminal_wireless");
        when(reach.of(any(), any(), any())).thenReturn(Why.OK);
    }

    private PlayerInteractEvent click(Action a, int x, Material m) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(a);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getPlayer()).thenReturn(player);
        when(e.getItem()).thenReturn(item);
        when(e.useInteractedBlock()).thenReturn(a == Action.RIGHT_CLICK_AIR ? Event.Result.DENY : Event.Result.ALLOW);
        if (m != null) {
            Block b = mock(Block.class);
            when(b.getWorld()).thenReturn(world);
            when(b.getX()).thenReturn(x);
            when(b.getY()).thenReturn(64);
            when(b.getZ()).thenReturn(-3);
            when(b.getType()).thenReturn(m);
            when(e.getClickedBlock()).thenReturn(b);
        }
        wireless.onInteract(e);
        return e;
    }

    @Test void aClickOnATerminalLinksIt() {
        verify(click(Action.RIGHT_CLICK_AIR, 0, null)).setCancelled(true);
        verify(lang).send(player, "device.wireless.unbound");
        verify(click(Action.RIGHT_CLICK_BLOCK, 1, Material.BARRIER)).setCancelled(true);
        verify(lang).send(player, "device.wireless.linked");
        assertTrue(opened.isEmpty(), "ligarla no la abre");
        WirelessItem.Bound to = new WirelessItem.Bound(terminal.id, terminal.pos);
        assertEquals(Optional.of(to), WirelessItem.bound(item));
        click(Action.RIGHT_CLICK_AIR, 0, null);
        click(Action.RIGHT_CLICK_BLOCK, 50, Material.STONE);
        assertEquals(List.of(to, to), opened);
        when(reach.of(player, terminal.id, terminal.pos)).thenReturn(Why.FAR);
        click(Action.RIGHT_CLICK_AIR, 0, null);
        verify(lang).send(player, "device.wireless.far");
        assertEquals(2, opened.size());
    }

    @Test void notToOneTheyCannotOpen() {
        may = false;
        verify(click(Action.RIGHT_CLICK_BLOCK, 1, Material.BARRIER)).setCancelled(true);
        verify(lang).send(player, "device.access-denied");
        assertTrue(WirelessItem.bound(item).isEmpty());
    }

    /** Un cofre, una puerta u otra pieza se abren como siempre. */
    @Test void itIsNotInTheWay() {
        click(Action.RIGHT_CLICK_BLOCK, 1, Material.BARRIER);
        device(TerminalAccessTest.INDEXER, 2);
        verify(click(Action.RIGHT_CLICK_BLOCK, 2, Material.BARRIER), never()).setCancelled(true);
        verify(click(Action.RIGHT_CLICK_BLOCK, 9, Material.CHEST), never()).setCancelled(true);
        verify(click(Action.LEFT_CLICK_AIR, 0, null), never()).setCancelled(true);
        assertTrue(opened.isEmpty());
    }

    @Test void aTouchedLinkIsNone() {
        for (String s : List.of("", "x 1 2 3 w", UUID.randomUUID() + " 1 2 w", UUID.randomUUID() + " 1 2 x w")) {
            data.put(WirelessItem.BOUND_KEY, s);
            assertTrue(WirelessItem.bound(item).isEmpty(), s);
        }
    }

    @Test void everyReasonHasItsText() {
        for (String l : List.of("es", "en", "pt_BR")) {
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/lang/" + l + ".yml"));
            for (Why w : Why.values()) if (w != Why.OK) assertTrue(y.isString(WirelessItem.key(w)), l + " " + w);
            for (Deposit.Why w : Deposit.Why.values()) if (w != Deposit.Why.OK) assertTrue(y.isString("menu.terminal.why." + w.name().toLowerCase()), l + " " + w);
        }
    }
}
