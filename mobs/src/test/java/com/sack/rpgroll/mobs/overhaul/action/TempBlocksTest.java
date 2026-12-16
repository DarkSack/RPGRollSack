package com.sack.rpgroll.mobs.overhaul.action;

import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TempBlocksTest {

    private final Plugin plugin = mock(Plugin.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final TempBlocks temp = new TempBlocks(plugin);
    private final Block magma = mock(Block.class);

    @BeforeEach
    void setUp() {
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getScheduler()).thenReturn(scheduler);
        BlockData data = mock(BlockData.class);
        when(data.getMaterial()).thenReturn(Material.MAGMA_BLOCK);
        when(magma.getType()).thenReturn(Material.MAGMA_BLOCK);
        temp.place(magma, data, 100);
    }

    @Test
    void miningATempBlockDropsNothing() {
        BlockBreakEvent event = new BlockBreakEvent(magma, mock(Player.class));
        temp.onBreak(event);
        assertFalse(event.isDropItems());
    }

    @Test
    void miningAnotherBlockDropsAsUsual() {
        BlockBreakEvent event = new BlockBreakEvent(mock(Block.class), mock(Player.class));
        temp.onBreak(event);
        assertTrue(event.isDropItems());
    }

    @Test
    void timerRemovesTheBlock() {
        ArgumentCaptor<Runnable> timer = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(eq(plugin), timer.capture(), eq(100L));
        timer.getValue().run();
        verify(magma).setType(Material.AIR, false);
        assertFalse(temp.isTemp(magma));
    }

    @Test
    void shutdownRemovesWhatIsLeft() {
        temp.restoreAll();
        verify(magma).setType(Material.AIR, false);
        assertFalse(temp.isTemp(magma));
    }

    @Test
    void aBlockReplacedByAPlayerIsLeftAlone() {
        when(magma.getType()).thenReturn(Material.STONE);
        temp.restoreAll();
        verify(magma, never()).setType(any(), anyBoolean());
    }

    @Test
    void tempGravelDoesNotFall() {
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(mock(FallingBlock.class), magma,
                mock(BlockData.class));
        temp.onChange(event);
        assertTrue(event.isCancelled());
    }

    /** El temporizador no puede llevarse lo que un jugador puso después en el mismo sitio. */
    @Test
    void aBlockPlacedOnTopIsNoLongerOurs() {
        BlockPlaceEvent event = mock(BlockPlaceEvent.class);
        when(event.getBlockPlaced()).thenReturn(magma);
        temp.onPlace(event);
        temp.restoreAll();
        verify(magma, never()).setType(any(), anyBoolean());
    }
}
