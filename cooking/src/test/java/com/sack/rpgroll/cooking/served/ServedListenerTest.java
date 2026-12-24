package com.sack.rpgroll.cooking.served;

import com.sack.rpgroll.cooking.item.Live;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServedListenerTest {

    private final Table t = new Table();
    private final List<Runnable> later = new ArrayList<>();
    private final ServedListener listener = new ServedListener(t.service, block -> block.getType() == Material.CHEST, later::add);

    private PlayerInteractEvent click(boolean sneaking, BlockFace face, ItemStack hand) {
        Player player = t.player(5);
        when(player.isSneaking()).thenReturn(sneaking);
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getPlayer()).thenReturn(player);
        when(e.getClickedBlock()).thenReturn(t.table);
        when(e.getBlockFace()).thenReturn(face);
        when(e.getItem()).thenReturn(hand);
        listener.onInteract(e);
        return e;
    }

    @Test
    void sneakingServes() {
        verify(click(true, BlockFace.UP, Live.stack(own("cake"), 1))).setCancelled(true);
        assertEquals("cake", t.served());
    }

    @Test
    void standingStillEats() {
        for (PlayerInteractEvent e : List.of(click(false, BlockFace.UP, Live.stack(own("cake"), 1)),
                click(true, BlockFace.NORTH, Live.stack(own("cake"), 1)), click(true, BlockFace.UP, Live.stack(own("flour"), 1)))) {
            verify(e, never()).setCancelled(true);
        }
        assertEquals("nada", t.served());
    }

    @Test
    void notOnStationsOrCrops() {
        t.table.setType(Material.CHEST);
        click(true, BlockFace.UP, Live.stack(own("cake"), 1));
        t.table.setType(Material.STONE);
        t.world.block(0, 65, 0).setType(Material.CHEST);
        click(true, BlockFace.UP, Live.stack(own("cake"), 1));
        assertEquals("nada", t.served());
    }

    /** El juego avisa una vez por mano: solo cuenta la principal. */
    @Test
    void oneClickOneBite() {
        Entity dish = t.serve("lemonade");
        Player player = t.player(5);
        for (EquipmentSlot hand : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND)) {
            t.world.time += 100;
            PlayerInteractEntityEvent e = mock(PlayerInteractEntityEvent.class);
            when(e.getRightClicked()).thenReturn(dish);
            when(e.getPlayer()).thenReturn(player);
            when(e.getHand()).thenReturn(hand);
            listener.onUse(e);
            verify(e).setCancelled(true);
        }
        assertEquals("glass", t.served());
    }

    @Test
    void hittingTakes() {
        Entity dish = t.serve("cake");
        Player player = t.player(5, new ItemStack[1]);
        PrePlayerAttackEntityEvent e = mock(PrePlayerAttackEntityEvent.class);
        when(e.getAttacked()).thenReturn(dish);
        when(e.getPlayer()).thenReturn(player);
        listener.onAttack(e);
        verify(e).setCancelled(true);
        assertTrue(t.entities.isEmpty());
    }

    /** Cada forma de quedarse sin mesa suelta un plato, y solo uno, cuando el bloque ya no está. */
    @Test
    void supportGone() {
        BlockBreakEvent broken = mock(BlockBreakEvent.class);
        when(broken.getBlock()).thenReturn(t.table);
        EntityExplodeEvent blown = mock(EntityExplodeEvent.class);
        when(blown.blockList()).thenReturn(new ArrayList<>(List.of(t.table)));
        BlockPistonExtendEvent pushed = mock(BlockPistonExtendEvent.class);
        Block piston = t.world.block(-1, 64, 0);
        when(pushed.getBlocks()).thenReturn(List.of(t.table));
        when(pushed.getBlock()).thenReturn(piston);
        when(pushed.getDirection()).thenReturn(BlockFace.EAST);
        BlockBurnEvent burnt = mock(BlockBurnEvent.class);
        when(burnt.getBlock()).thenReturn(t.table);
        int drops = 0;
        for (Consumer<ServedListener> way : List.<Consumer<ServedListener>>of(l -> l.onBreak(broken), l -> l.onExplode(blown),
                l -> l.onPiston(pushed), l -> l.onBurn(burnt))) {
            Table.top(t.table, 1);
            t.serve("cake");
            way.accept(listener);
            assertEquals("cake", t.served(), "hasta el tick siguiente sigue ahí");
            Table.air(t.table);
            later.forEach(Runnable::run);
            later.clear();
            assertEquals(++drops, t.world.dropped.size());
            assertTrue(t.entities.isEmpty());
        }
    }

    @Test
    void aBlockOnTopDropsIt() {
        t.serve("cake");
        Block above = t.world.block(0, 65, 0);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getBlock()).thenReturn(above);
        listener.onPlace(e);
        Table.top(above, 1);
        later.forEach(Runnable::run);
        assertEquals(1, t.world.dropped.size());
    }

    @Test
    void unloadingKeepsTheDrawing() {
        Entity dish = t.serve("cake");
        EntityRemoveEvent e = mock(EntityRemoveEvent.class);
        when(e.getEntity()).thenReturn(dish);
        when(e.getCause()).thenReturn(EntityRemoveEvent.Cause.UNLOAD);
        listener.onRemove(e);
        assertEquals(1, t.drawings().size());
        when(e.getCause()).thenReturn(EntityRemoveEvent.Cause.DEATH);
        listener.onRemove(e);
        assertTrue(t.drawings().isEmpty());
    }
}
