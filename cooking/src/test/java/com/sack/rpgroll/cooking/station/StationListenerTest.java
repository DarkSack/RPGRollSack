package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.ExplosionResult;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StationListenerTest {

    private final World world = new World();
    private final LangManager lang = mock(LangManager.class);
    private final List<Station> opened = new ArrayList<>();
    private final StationListener listener = new StationListener(world.service, lang, (p, s) -> opened.add(s),
            (player, block, item) -> !world.protectedLand, block -> block.getType() == Material.CHEST,
            block -> block.getType() == Material.TRIPWIRE);

    private PlayerInteractEvent click(Player player, Block block, BlockFace face, ItemStack hand) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getHand()).thenReturn(EquipmentSlot.HAND);
        when(e.getPlayer()).thenReturn(player);
        when(e.getClickedBlock()).thenReturn(block);
        when(e.getBlockFace()).thenReturn(face);
        when(e.getItem()).thenReturn(hand);
        listener.onInteract(e);
        return e;
    }

    private Player player() {
        Player player = world.player(Live.inventory(null, null, null));
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        return player;
    }

    /** El cultivo se atiende en su clase: ni se tapa ni se gasta la estación. */
    @Test
    void notOverACrop() {
        Block soil = world.block(0, 63, 0);
        Block plant = world.block(0, 64, 0);
        plant.setType(Material.TRIPWIRE);
        when(plant.isReplaceable()).thenReturn(true);
        ItemStack hand = Live.stack(own("mill"), 2);
        for (Block clicked : List.of(soil, plant)) {
            PlayerInteractEvent e = click(player(), clicked, BlockFace.UP, hand);
            verify(e, never()).setCancelled(true);
        }
        assertEquals(Material.TRIPWIRE, plant.getType());
        assertEquals(2, hand.getAmount());
    }

    @Test
    void placesFromTheHand() {
        Block floor = world.block(0, 63, 0);
        Block target = world.block(0, 64, 0);
        when(target.isReplaceable()).thenReturn(true);
        ItemStack hand = Live.stack(own("mill"), 2);

        world.protectedLand = true;
        click(player(), floor, BlockFace.UP, hand);
        assertTrue(world.service.at(target).isEmpty());
        assertEquals(2, hand.getAmount());

        world.protectedLand = false;
        PlayerInteractEvent e = click(player(), floor, BlockFace.UP, hand);
        verify(e).setCancelled(true);
        assertEquals(StationKind.MILL, world.service.at(target).orElseThrow().state().kind());
        assertEquals(StationService.CARRIER, target.getType());
        assertEquals(1, hand.getAmount());
        verify(world.displays).show(any());
    }

    /** De pie, un cofre se abre; agachado se coloca contra él. */
    @Test
    void chestsOpenFirst() {
        Block chest = world.block(3, 64, 0);
        chest.setType(Material.CHEST);
        when(world.block(3, 65, 0).isReplaceable()).thenReturn(true);
        verify(click(player(), chest, BlockFace.UP, Live.stack(own("mill"), 1)), never()).setCancelled(true);
        Player sneaking = player();
        when(sneaking.isSneaking()).thenReturn(true);
        click(sneaking, chest, BlockFace.UP, Live.stack(own("mill"), 1));
        assertTrue(world.service.at(world.block(3, 65, 0)).isPresent());
    }

    @Test
    void opensOnClickUnlessProtected() {
        Station mill = world.place(StationKind.MILL);
        world.protectedLand = true;
        verify(click(player(), mill.block(), BlockFace.NORTH, null)).setCancelled(true);
        assertTrue(opened.isEmpty());
        verify(lang).send(any(), eq("station.denied"));
        world.protectedLand = false;
        click(player(), mill.block(), BlockFace.NORTH, null);
        assertEquals(List.of(mill), opened);
    }

    /** La maceta deja el clic a la semilla o a la planta; solo se guarda de lo que la estropea. */
    @Test
    void thePlanterLetsTheClickThrough() {
        Station planter = world.place(StationKind.PLANTER);
        for (ItemStack hand : new ItemStack[]{null, Live.stack(own("tomato_seeds"), 1), Live.stack(own("mc:bone_meal"), 1)}) {
            verify(click(player(), planter.block(), BlockFace.UP, hand), never()).setCancelled(true);
        }
        for (String hand : List.of("mc:iron_axe", "mc:water_bucket")) {
            verify(click(player(), planter.block(), BlockFace.UP, Live.stack(own(hand), 1))).setCancelled(true);
        }
        assertTrue(opened.isEmpty());
        Block next = planter.block().getRelative(BlockFace.NORTH);
        when(next.isReplaceable()).thenReturn(true);
        click(player(), planter.block(), BlockFace.NORTH, Live.stack(own("planter"), 1));
        assertEquals(StationKind.PLANTER, world.service.at(next).orElseThrow().state().kind());
    }

    /** Con un cubo en la mano se llena sin abrir nada. */
    @Test
    void bucketGoesStraightIn() {
        Station pot = world.place(StationKind.POT);
        Player player = world.player(Live.inventory(Live.stack(own("mc:water_bucket"), 1)));
        click(player, pot.block(), BlockFace.NORTH, player.getInventory().getItem(0));
        assertEquals(3, pot.state().water());
        assertTrue(opened.isEmpty());
    }

    private void breakBlock(BlockBreakEvent e, Player player, Block block) {
        when(e.getPlayer()).thenReturn(player);
        when(e.getBlock()).thenReturn(block);
        listener.onBreak(e);
        verify(e).setCancelled(true);
    }

    @Test
    void breakingDropsItOnce() {
        Station mill = world.place(StationKind.MILL);
        Block block = mill.block();
        world.protectedLand = true;
        breakBlock(mock(BlockBreakEvent.class), player(), block);
        assertTrue(world.dropped.isEmpty());

        world.protectedLand = false;
        breakBlock(mock(BlockBreakEvent.class), player(), block);
        BlockBreakEvent again = mock(BlockBreakEvent.class);
        when(again.getBlock()).thenReturn(block);
        listener.onBreak(again);
        verify(again, never()).setCancelled(true);
        assertEquals(Map.of(own("mill"), 1), Live.count(world.dropped.toArray(ItemStack[]::new)));
    }

    @Test
    void creativeAndMachines() {
        Station mill = world.place(StationKind.MILL);
        breakBlock(mock(MachineBreakEvent.class), player(), mill.block());
        assertTrue(world.service.at(mill.block()).isPresent(), "una máquina no la rompe");

        Player creative = player();
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);
        breakBlock(mock(BlockBreakEvent.class), creative, mill.block());
        assertTrue(world.service.at(mill.block()).isEmpty());
        assertTrue(world.dropped.isEmpty(), "en creativo no suelta la estación");
    }

    @Test
    void explosionsBreakItCleanly() {
        Station mill = world.place(StationKind.MILL);
        List<Block> blocks = new ArrayList<>(List.of(mill.block(), world.block(1, 64, 0)));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(blocks);
        when(e.getExplosionResult()).thenReturn(ExplosionResult.DESTROY);
        listener.onEntityExplode(e);
        assertEquals(1, blocks.size());
        assertTrue(world.saved.isEmpty());
        assertEquals(1, world.dropped.size());
    }

    @Test
    void pistonsAndEndermenCannotMoveIt() {
        Station mill = world.place(StationKind.MILL);
        BlockPistonExtendEvent piston = mock(BlockPistonExtendEvent.class);
        when(piston.getBlocks()).thenReturn(List.of(mill.block()));
        listener.onPistonExtend(piston);
        verify(piston).setCancelled(true);
        EntityChangeBlockEvent enderman = mock(EntityChangeBlockEvent.class);
        when(enderman.getBlock()).thenReturn(mill.block());
        listener.onEntityChange(enderman);
        verify(enderman).setCancelled(true);
        assertEquals(Material.WAXED_COPPER_GRATE, mill.block().getType());
    }

    /** Una carga de viento avisa de los bloques que toca, pero no rompe ninguno. */
    @Test
    void windChargesDoNotBreakIt() {
        Station mill = world.place(StationKind.MILL);
        List<Block> blocks = new ArrayList<>(List.of(mill.block()));
        EntityExplodeEvent e = mock(EntityExplodeEvent.class);
        when(e.blockList()).thenReturn(blocks);
        when(e.getExplosionResult()).thenReturn(ExplosionResult.TRIGGER_BLOCK);
        listener.onEntityExplode(e);
        assertEquals(mill, world.service.at(mill.block()).orElseThrow());
        assertTrue(world.dropped.isEmpty());
    }
}
