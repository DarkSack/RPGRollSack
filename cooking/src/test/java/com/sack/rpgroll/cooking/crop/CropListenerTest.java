package com.sack.rpgroll.cooking.crop;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.Live;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CropListenerTest {

    private final Garden g = new Garden();
    private final LangManager lang = mock(LangManager.class);
    private final List<Block> opened = new ArrayList<>();
    private final CropListener listener = new CropListener(g.service, lang, (p, block) -> opened.add(block),
            block -> block.getType() == Material.CHEST);

    @BeforeEach
    void survival() {
        when(g.player.getGameMode()).thenReturn(GameMode.SURVIVAL);
    }

    private PlayerInteractEvent click(Block block, BlockFace face, ItemStack hand) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getPlayer()).thenReturn(g.player);
        when(e.getClickedBlock()).thenReturn(block);
        when(e.getBlockFace()).thenReturn(face);
        when(e.getItem()).thenReturn(hand);
        listener.onInteract(e);
        return e;
    }

    private Block ripe(String crop) {
        Block block = g.plant(crop);
        g.run(4 * Garden.crop(crop).stageTicks() + 200);
        return block;
    }

    @Test
    void sowsWithAClick() {
        ItemStack seeds = Garden.seeds("tomato", 3);
        Block soil = g.soil(4, 4);
        verify(click(soil, BlockFace.UP, seeds)).setCancelled(true);
        assertEquals("tomato", g.at(Garden.above(soil)).crop);
        assertEquals(2, seeds.getAmount());
        click(g.soil(5, 4), BlockFace.NORTH, seeds);
        assertEquals(2, seeds.getAmount(), "por el lado no se siembra");
        when(g.player.getGameMode()).thenReturn(GameMode.CREATIVE);
        click(g.soil(5, 4), BlockFace.UP, seeds);
        assertEquals(2, seeds.getAmount());
        assertTrue(g.service.at(Garden.above(g.soil(5, 4))).isPresent());
    }

    @Test
    void saysWhyNot() {
        ItemStack seeds = Garden.seeds("tomato", 3);
        Block stone = g.world.block(1, 63, 1);
        stone.setType(Material.STONE);
        click(stone, BlockFace.UP, seeds);
        verify(lang).send(g.player, "crop.no_soil");
        click(stone, BlockFace.UP, Garden.seeds("lemon", 1));
        verify(lang).send(g.player, "crop.no_dirt");
        g.protectedLand = true;
        click(g.soil(4, 4), BlockFace.UP, seeds);
        verify(lang).send(g.player, "crop.denied");
        Block chest = g.world.block(2, 63, 1);
        chest.setType(Material.CHEST);
        verify(click(chest, BlockFace.UP, seeds), never()).setCancelled(anyBoolean());
        assertEquals(3, seeds.getAmount());
    }

    /** El clic atraviesa el agua y da en el fondo: la planta va encima del agua. */
    @Test
    void sowsThroughTheWater() {
        ItemStack seeds = Garden.seeds("rice", 3);
        Block bottom = g.world.block(4, 62, 4);
        bottom.setType(Material.DIRT);
        click(bottom, BlockFace.UP, seeds);
        verify(lang).send(g.player, "crop.no_water");
        Block water = g.world.block(4, 63, 4);
        water.setType(Material.WATER);
        g.shallow = false;
        click(bottom, BlockFace.UP, seeds);
        verify(lang, org.mockito.Mockito.times(2)).send(g.player, "crop.no_water");
        g.shallow = true;
        click(bottom, BlockFace.UP, seeds);
        assertEquals("rice", g.at(Garden.above(water)).crop);
        assertEquals(2, seeds.getAmount());
        assertEquals(Material.WATER, water.getType());
        click(bottom, BlockFace.UP, null);
        assertEquals(List.of(Garden.above(water)), opened, "y se mira igual");
    }

    /** La alfombra no se sostiene sola: el juego la quita en cuanto cambia algo al lado. */
    @Test
    void neighboursDoNotBreakIt() {
        g.fragile = true;
        Block block = g.plant("cucumber");
        for (boolean held : new boolean[]{true, false}) {
            if (!held) {
                g.soil(4, 4).setType(Material.DIRT);
            }
            BlockDestroyEvent e = mock(BlockDestroyEvent.class);
            when(e.getBlock()).thenReturn(block);
            listener.onDestroy(e);
            verify(e, held ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
            assertEquals(held, g.service.at(block).isPresent());
            assertEquals(held ? 0 : 1, g.dropped("cucumber_seeds"));
        }
    }

    /** El brote de un árbol aparta la hierba en la que se pulsa. */
    @Test
    void saplingThroughTheGrass() {
        Block dirt = g.world.block(3, 63, 3);
        dirt.setType(Material.GRASS_BLOCK);
        Block grass = Garden.above(dirt);
        grass.setType(Material.SHORT_GRASS);
        click(grass, BlockFace.NORTH, Garden.seeds("lemon", 1));
        assertEquals("lemon", g.at(grass).crop);
    }

    @Test
    void oneClickHarvestsFeedsOrLooks() {
        Block block = g.plant("tomato");
        click(block, BlockFace.UP, null);
        assertEquals(List.of(block), opened);
        ItemStack compost = Live.stack(own("compost"), 2);
        click(g.soil(4, 4), BlockFace.UP, compost); // la planta pequeña se pulsa mal: vale su tierra
        assertEquals(1, compost.getAmount());
        g.run(4 * 4800 + 200);
        click(block, BlockFace.UP, compost);
        assertEquals(1, compost.getAmount(), "madura se cosecha, lleve lo que lleve");
        assertTrue(g.bag("tomato") >= 2);
        assertEquals(1, opened.size());
        g.run(4800 + 200);
        g.protectedLand = true;
        click(block, BlockFace.UP, null);
        verify(lang).send(g.player, "crop.denied");
    }

    @Test
    void theOtherHandDoesNothing() {
        Block block = ripe("tomato");
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.OFF_HAND);
        when(e.getPlayer()).thenReturn(g.player);
        when(e.getClickedBlock()).thenReturn(block);
        listener.onInteract(e);
        verify(e).setCancelled(true);
        assertEquals(0, g.bag("tomato"));
    }

    @Test
    void breakingUnripeGivesTheSeed() {
        Block block = g.plant("tomato");
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(block);
        when(e.getPlayer()).thenReturn(g.player);
        listener.onBreak(e);
        verify(e).setCancelled(true);
        assertEquals(1, g.dropped("tomato_seeds"));
        assertEquals(Material.AIR, block.getType());
    }

    @Test
    void machinesDoNotHarvest() {
        Block block = ripe("tomato");
        MachineBreakEvent e = mock(MachineBreakEvent.class);
        when(e.getBlock()).thenReturn(block);
        listener.onBreak(e);
        verify(e).setCancelled(true);
        assertTrue(g.service.at(block).isPresent());
    }

    /** Agua, pistón, fuego, explosión y la rotura del juego: suelta lo suyo una vez y nunca hilo. */
    @Test
    void neverDropsString() {
        BlockFace west = BlockFace.WEST;
        List<Consumer<Block>> ways = List.of(
                b -> listener.onFlow(new BlockFromToEvent(b.getRelative(west), b)),
                b -> listener.onPistonExtend(new BlockPistonExtendEvent(b.getRelative(west), List.of(b), BlockFace.EAST)),
                b -> listener.onBurn(new BlockBurnEvent(b, b.getRelative(west))),
                b -> {
                    boolean there = g.service.at(b).isPresent();
                    BlockDestroyEvent e = mock(BlockDestroyEvent.class);
                    when(e.getBlock()).thenReturn(b);
                    listener.onDestroy(e);
                    verify(e, there ? org.mockito.Mockito.times(1) : never()).setWillDrop(false);
                },
                b -> {
                    boolean there = g.service.at(b).isPresent();
                    List<Block> hit = new ArrayList<>(List.of(b, g.world.block(9, 60, 9)));
                    EntityExplodeEvent e = mock(EntityExplodeEvent.class);
                    when(e.blockList()).thenReturn(hit);
                    when(e.getExplosionResult()).thenReturn(ExplosionResult.DESTROY);
                    listener.onEntityExplode(e);
                    assertEquals(there ? 1 : 2, hit.size());
                });
        for (Consumer<Block> way : ways) {
            Block block = ripe("tomato");
            g.run(8000); // la tierra se va gastando y tarda más
            g.world.dropped.clear();
            way.accept(block);
            way.accept(block);
            assertTrue(g.service.at(block).isEmpty());
            assertEquals(Material.AIR, block.getType());
            assertTrue(g.dropped("tomato") >= 2 && g.dropped("tomato") <= 3, g.world.dropped.toString());
        }
    }

    @Test
    void windChargeDoesNothing() {
        Block block = g.plant("tomato");
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(new ArrayList<>(List.of(block)));
        when(e.getExplosionResult()).thenReturn(ExplosionResult.TRIGGER_BLOCK);
        listener.onEntityExplode(e);
        assertTrue(g.service.at(block).isPresent());
    }

    @Test
    void physicsAsksForRepair() {
        Block block = g.plant("tomato");
        g.looks.put(block, "torcido");
        BlockPhysicsEvent e = mock(BlockPhysicsEvent.class);
        when(e.getBlock()).thenReturn(block);
        listener.onPhysics(e);
        g.service.tick();
        assertEquals("sprout_broad", g.looks.get(block));
    }

    @Test
    void steppingDoesNothing() {
        for (boolean ours : new boolean[]{true, false}) {
            Tripwire wire = mock(Tripwire.class);
            when(wire.isDisarmed()).thenReturn(ours);
            Block block = mock(Block.class);
            when(block.getType()).thenReturn(Material.TRIPWIRE);
            when(block.getBlockData()).thenReturn(wire);
            EntityInsideBlockEvent e = mock(EntityInsideBlockEvent.class);
            when(e.getBlock()).thenReturn(block);
            listener.onInside(e);
            verify(e, ours ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
        }
    }

    @Test
    void dryFarmlandStays() {
        g.plant("tomato");
        for (int x : new int[]{4, 5}) {
            Block soil = g.soil(x, 4);
            BlockFadeEvent e = mock(BlockFadeEvent.class);
            when(e.getBlock()).thenReturn(soil);
            listener.onFade(e);
            verify(e, x == 4 ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
        }
    }

    @Test
    void nothingIsBuiltOverOne() {
        Block block = g.plant("tomato");
        block.setType(Material.STONE); // así llega el evento
        org.bukkit.block.BlockState before = mock(org.bukkit.block.BlockState.class);
        when(before.getType()).thenReturn(Material.STRUCTURE_VOID);
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getBlockReplacedState()).thenReturn(before);
        when(e.getBlock()).thenReturn(block);
        listener.onPlace(e);
        verify(e).setCancelled(true);
    }

    /** El juego ya leyó el hilo antes de avisar y soltaría su cuerda: esa pasada se anula, y el agua vuelve al hueco. */
    @Test
    void waterTakesItWithoutString() {
        Block block = g.plant("tomato");
        for (boolean there : new boolean[]{true, false}) {
            BlockFromToEvent e = mock(BlockFromToEvent.class);
            when(e.getToBlock()).thenReturn(block);
            listener.onFlow(e);
            verify(e, there ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
            assertEquals(Material.AIR, block.getType());
        }
    }

    /** Copiado con WorldEdit o devuelto al deshacer: el bloque está, pero no hay planta. Se quita sin soltar nada. */
    @Test
    void leftoverBlockGivesNothing() {
        BlockFace west = BlockFace.WEST;
        List<Consumer<Block>> ways = List.of(
                b -> listener.onFlow(new BlockFromToEvent(b.getRelative(west), b)),
                b -> listener.onPistonExtend(new BlockPistonExtendEvent(b.getRelative(west), List.of(b), BlockFace.EAST)),
                b -> assertTrue(exploded(b).isEmpty()),
                b -> {
                    BlockBreakEvent e = mock(BlockBreakEvent.class);
                    when(e.getBlock()).thenReturn(b);
                    when(e.getPlayer()).thenReturn(g.player);
                    listener.onBreak(e);
                    verify(e).setCancelled(true);
                });
        for (Consumer<Block> way : ways) {
            Block block = g.world.block(9, 64, 9);
            block.setType(Material.TRIPWIRE);
            way.accept(block);
            assertEquals(Material.AIR, block.getType());
        }
        Block block = g.world.block(9, 64, 9);
        block.setType(Material.TRIPWIRE);
        BlockDestroyEvent e = mock(BlockDestroyEvent.class);
        when(e.getBlock()).thenReturn(block);
        listener.onDestroy(e);
        verify(e).setWillDrop(false);
        assertTrue(g.world.dropped.isEmpty());
    }

    /** En un chunk que no se entiende no se toca nada. */
    @Test
    void lockedChunkKeepsItsBlocks() {
        Block block = g.plant("tomato");
        g.world.saved.replaceAll((k, v) -> new byte[]{9, 9, 9});
        g.service.load(g.world.chunk);
        BlockFromToEvent flow = new BlockFromToEvent(block.getRelative(BlockFace.WEST), block);
        listener.onFlow(flow);
        assertTrue(flow.isCancelled());
        BlockPistonExtendEvent push = new BlockPistonExtendEvent(block.getRelative(BlockFace.WEST), List.of(block), BlockFace.EAST);
        listener.onPistonExtend(push);
        assertTrue(push.isCancelled());
        assertTrue(exploded(block).isEmpty(), "la explosión no la rompe");
        BlockDestroyEvent e = mock(BlockDestroyEvent.class);
        when(e.getBlock()).thenReturn(block);
        listener.onDestroy(e);
        verify(e).setCancelled(true);
        assertEquals(Material.TRIPWIRE, block.getType());
    }

    private List<Block> exploded(Block block) {
        List<Block> hit = new ArrayList<>(List.of(block));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(hit);
        when(e.getExplosionResult()).thenReturn(ExplosionResult.DESTROY);
        listener.onEntityExplode(e);
        return hit;
    }

    @Test
    void adventureOnlyLooks() {
        Block block = ripe("tomato");
        when(g.player.getGameMode()).thenReturn(GameMode.ADVENTURE);
        verify(click(block, BlockFace.UP, null)).setCancelled(true);
        assertEquals(0, g.bag("tomato"));
        assertEquals(List.of(), opened);
    }

    @Test
    void grassGivesSeeds() {
        Block grass = g.world.block(7, 64, 7);
        grass.setType(Material.SHORT_GRASS);
        ItemStack stick = Live.stack(own("mc:stick"), 1);
        when(g.inventory.getItemInMainHand()).thenReturn(stick);
        for (int i = 0; i < 300; i++) {
            BlockBreakEvent e = mock(BlockBreakEvent.class);
            when(e.getBlock()).thenReturn(grass);
            when(e.getPlayer()).thenReturn(g.player);
            when(e.isDropItems()).thenReturn(true);
            listener.onSeedBreak(e);
        }
        int found = g.world.dropped.size();
        assertTrue(found > 10 && found < 60, found + "");
        when(g.player.getGameMode()).thenReturn(GameMode.CREATIVE);
        for (int i = 0; i < 300; i++) {
            BlockBreakEvent e = mock(BlockBreakEvent.class);
            when(e.getBlock()).thenReturn(grass);
            when(e.getPlayer()).thenReturn(g.player);
            when(e.isDropItems()).thenReturn(true);
            listener.onSeedBreak(e);
        }
        assertEquals(found, g.world.dropped.size());
    }
}
