package com.sack.rpgroll.structures.project;

import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SiteGuardTest {
    final ProjectService projects = mock(ProjectService.class);
    final LangManager lang = mock(LangManager.class);
    final SiteGuard guard = new SiteGuard(projects, lang);
    final World world = mock(World.class);
    final Player player = mock(Player.class);
    final Block inside = block(11, 64, 21);
    final Block outside = block(30, 64, 21);

    Block block(int x, int y, int z) {
        Block b = mock(Block.class);
        when(b.getWorld()).thenReturn(world);
        when(b.getX()).thenReturn(x);
        when(b.getY()).thenReturn(y);
        when(b.getZ()).thenReturn(z);
        return b;
    }

    @BeforeEach void setUp() {
        when(world.getName()).thenReturn("world");
        when(projects.siteAt(anyString(), anyInt(), anyInt(), anyInt())).thenReturn(Optional.empty());
        when(projects.siteAt("world", 11, 64, 21)).thenReturn(Optional.of(mock(Project.class)));
    }

    @Test void breakingABlockOfAProjectUnderConstructionIsDenied() {
        BlockBreakEvent e = new BlockBreakEvent(inside, player);
        guard.onBreak(e);
        assertTrue(e.isCancelled());
        verify(lang).send(player, SiteGuard.KEY);
    }

    @Test void outsideTheSiteNothingChanges() {
        BlockBreakEvent e = new BlockBreakEvent(outside, player);
        guard.onBreak(e);
        assertFalse(e.isCancelled());
        verifyNoInteractions(lang);
    }

    @Test void bypassCanTouchIt() {
        when(player.hasPermission(SiteGuard.BYPASS)).thenReturn(true);
        BlockBreakEvent e = new BlockBreakEvent(inside, player);
        guard.onBreak(e);
        assertFalse(e.isCancelled());
    }

    @Test void openingAChestOrDoorOfTheSiteIsDenied() {
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, inside,
                org.bukkit.block.BlockFace.UP, EquipmentSlot.HAND);
        guard.onUse(e);
        assertTrue(e.isCancelled());
        verify(lang).send(player, SiteGuard.KEY);
        // La otra mano repite el clic: se niega sin otro mensaje.
        PlayerInteractEvent off = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, inside,
                org.bukkit.block.BlockFace.UP, EquipmentSlot.OFF_HAND);
        guard.onUse(off);
        assertTrue(off.isCancelled());
        verify(lang, times(1)).send(player, SiteGuard.KEY);
    }

    @Test void explosionsSpareTheSite() {
        List<Block> blocks = new ArrayList<>(List.of(inside, outside));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(blocks);
        guard.onExplode(e);
        assertEquals(List.of(outside), blocks);
    }
}
