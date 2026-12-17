package com.sack.rpgroll.mobs.overhaul.action;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TempBlocksTest {

    private final Plugin plugin = mock(Plugin.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final ProtectedLand land = mock(ProtectedLand.class);
    private final TempBlocks temp = new TempBlocks(plugin, land);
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

    // ============ Bloques que se lleva una criatura y vuelven ============

    private final World world = mock(World.class);
    private final BlockData log = mock(BlockData.class);

    private Block trunk() {
        Block trunk = mock(Block.class);
        when(trunk.getWorld()).thenReturn(world);
        when(trunk.getBlockData()).thenReturn(log);
        when(trunk.getBoundingBox()).thenReturn(new BoundingBox());
        when(trunk.isReplaceable()).thenReturn(true);
        return trunk;
    }

    private void occupied(LivingEntity... entities) {
        when(world.getNearbyEntities(any(BoundingBox.class), any())).thenReturn(List.of(entities));
    }

    private Runnable timer(long ticks) {
        ArgumentCaptor<Runnable> timer = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(eq(plugin), timer.capture(), eq(ticks));
        return timer.getValue();
    }

    @Test
    void aTakenBlockComesBackAsItWas() {
        Block trunk = trunk();
        temp.take(trunk, 200);
        verify(trunk).setType(Material.AIR, false);
        timer(200).run();
        verify(trunk).setBlockData(log, false);
    }

    /** Volver encima de alguien lo asfixiaría. */
    @Test
    void itWaitsUntilNobodyIsStandingThere() {
        Block trunk = trunk();
        temp.take(trunk, 200);
        occupied(mock(Player.class));
        timer(200).run();
        verify(trunk, never()).setBlockData(any(), anyBoolean());
        occupied();
        timer(20).run();
        verify(trunk).setBlockData(log, false);
    }

    @Test
    void itDoesNotCrushWhatAPlayerBuiltInTheGap() {
        Block trunk = trunk();
        temp.take(trunk, 200);
        when(trunk.isReplaceable()).thenReturn(false);
        timer(200).run();
        verify(trunk, never()).setBlockData(any(), anyBoolean());
    }

    @Test
    void shutdownGivesBackWhatWasTakenEvenIfSomeoneIsThere() {
        Block trunk = trunk();
        temp.take(trunk, 200);
        occupied(mock(Player.class));
        temp.restoreAll();
        verify(trunk).setBlockData(log, false);
    }

    /** Un cofre volvería vacío: lo que guarda no está en su BlockData. */
    @Test
    void blocksWithContentsAreNeverTaken() {
        Block chest = trunk();
        when(chest.getState(false)).thenReturn(mock(TileState.class));
        PluginManager events = mock(PluginManager.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
                MockedStatic<ExplosionScope> scope = mockStatic(ExplosionScope.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(events);
            scope.when(() -> ExplosionScope.griefing(world)).thenReturn(true);
            assertFalse(temp.mayTake(mock(Zombie.class), chest));
        }
    }

    @Test
    void protectedLandAndMobGriefingAreRespected() {
        Block trunk = trunk();
        PluginManager events = mock(PluginManager.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
                MockedStatic<ExplosionScope> scope = mockStatic(ExplosionScope.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(events);
            assertFalse(temp.mayTake(mock(Zombie.class), trunk));
            scope.when(() -> ExplosionScope.griefing(world)).thenReturn(true);
            assertTrue(temp.mayTake(mock(Zombie.class), trunk));
            doAnswer(i -> {
                i.<EntityChangeBlockEvent>getArgument(0).setCancelled(true);
                return null;
            }).when(events).callEvent(any());
            assertFalse(temp.mayTake(mock(Zombie.class), trunk));
        }
    }

    /** GriefPrevention no cancela el evento de un zombi ni de un esqueleto: hay que preguntarle aparte. */
    @Test
    void claimedLandIsNeverTouchedEvenIfNobodyCancels() {
        Block trunk = trunk();
        BlockData snow = mock(BlockData.class);
        PluginManager events = mock(PluginManager.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
                MockedStatic<ExplosionScope> scope = mockStatic(ExplosionScope.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(events);
            scope.when(() -> ExplosionScope.griefing(world)).thenReturn(true);
            assertTrue(temp.mayChange(mock(Zombie.class), trunk, snow));
            when(land.covers(trunk)).thenReturn(true);
            assertFalse(temp.mayTake(mock(Zombie.class), trunk));
            assertFalse(temp.mayChange(mock(Zombie.class), trunk, snow));
        }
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
