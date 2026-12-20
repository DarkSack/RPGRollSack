package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.fakes.FakeChunks;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.listener.BlockListener;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** El tablero y el campamento, puestos en el mundo. Está en este paquete por Screen. */
class BlockListenerTest {

    static final String ITEMS = """
            items:
              tablero: { kind: BOARD, material: LECTERN, board: campo }
              perdido: { kind: BOARD, material: LECTERN, board: borrado }
              campamento: { kind: CAMP, material: CAMPFIRE }
              moneda: { kind: PLAIN, material: GOLD_BLOCK }
            """;

    final Screen screen = new Screen(BoardMenuTest.YAML);
    final FakeChunks chunks = new FakeChunks();
    final PlacedBlocks placed = new PlacedBlocks();
    final BlockListener listener = new BlockListener(screen.services, placed);
    final Block block = chunks.block(0, 64, 0, Material.LECTERN);
    final Block plain = chunks.block(1, 64, 0, Material.LECTERN);

    BlockListenerTest() {
        screen.own = Settings.items(ITEMS);
        when(screen.player.getGameMode()).thenReturn(GameMode.SURVIVAL);
    }

    BlockPlaceEvent place(ItemStack item, boolean canBuild) {
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(item);
        when(e.getBlockPlaced()).thenReturn(block);
        when(e.getPlayer()).thenReturn(screen.player);
        when(e.canBuild()).thenReturn(canBuild);
        listener.onPlace(e);
        listener.onPlaced(e);
        return e;
    }

    @Test
    void placingWritesItDown() {
        verify(place(Stacks.own(Material.LECTERN, "tablero", 1), true), never()).setCancelled(true);
        assertEquals(Optional.of("tablero"), placed.at(block));
    }

    /** La protección del inicio dice que no se puede construir sin cancelar el evento. */
    @Test
    void whatIsNotPlacedIsNotWrittenDown() {
        place(Stacks.own(Material.LECTERN, "tablero", 1), false);
        assertEquals(Optional.empty(), placed.at(block));
        place(Stacks.plain(Material.LECTERN, 1), true);
        assertEquals(Optional.empty(), placed.at(block));
    }

    /** Puesta como bloque perdería su marca: se volvería oro de verdad. */
    @Test
    void theOthersCannotBePlaced() {
        verify(place(Stacks.own(Material.GOLD_BLOCK, "moneda", 1), true)).setCancelled(true);
        verify(place(Stacks.own(Material.LECTERN, "quitado_del_archivo", 1), true)).setCancelled(true);
        assertEquals(Optional.empty(), placed.at(block));
    }

    BlockBreakEvent destroy(Block b) {
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(b);
        when(e.getPlayer()).thenReturn(screen.player);
        when(e.isDropItems()).thenReturn(true);
        listener.onBreak(e);
        return e;
    }

    @Test
    void breakingGivesItBack() {
        placed.put(block, "tablero");
        verify(destroy(block)).setDropItems(false);
        verify(chunks.world).dropItemNaturally(any(Location.class),
                argThat((ItemStack s) -> OwnItems.id(s).equals(Optional.of("tablero"))));
        assertEquals(Optional.empty(), placed.at(block));
        verify(destroy(plain), never()).setDropItems(anyBoolean());

        clearInvocations(chunks.world);
        when(screen.player.getGameMode()).thenReturn(GameMode.CREATIVE);
        placed.put(block, "tablero");
        destroy(block);
        verify(chunks.world, never()).dropItemNaturally(any(), any());
        assertEquals(Optional.empty(), placed.at(block));
    }

    @Test
    void nothingElseBreaksIt() {
        placed.put(block, "tablero");
        EntityExplodeEvent creeper = mock(EntityExplodeEvent.class);
        List<Block> hit = new ArrayList<>(List.of(block, plain));
        when(creeper.blockList()).thenReturn(hit);
        listener.onExplode(creeper);
        assertEquals(List.of(plain), hit);
        BlockExplodeEvent bed = mock(BlockExplodeEvent.class);
        List<Block> hitToo = new ArrayList<>(List.of(block, plain));
        when(bed.blockList()).thenReturn(hitToo);
        listener.onBlockExplode(bed);
        assertEquals(List.of(plain), hitToo);

        for (Block b : List.of(block, plain)) {
            var times = b == block ? org.mockito.Mockito.times(1) : never();
            BlockBurnEvent fire = mock(BlockBurnEvent.class);
            when(fire.getBlock()).thenReturn(b);
            listener.onBurn(fire);
            verify(fire, times).setCancelled(true);
            EntityChangeBlockEvent wither = mock(EntityChangeBlockEvent.class);
            when(wither.getBlock()).thenReturn(b);
            listener.onEntityChange(wither);
            verify(wither, times).setCancelled(true);
            BlockPistonExtendEvent push = mock(BlockPistonExtendEvent.class);
            when(push.getBlocks()).thenReturn(List.of(b));
            listener.onPush(push);
            verify(push, times).setCancelled(true);
            BlockPistonRetractEvent pull = mock(BlockPistonRetractEvent.class);
            when(pull.getBlocks()).thenReturn(List.of(b));
            listener.onPull(pull);
            verify(pull, times).setCancelled(true);
        }
    }

    PlayerInteractEvent use(Block b, ItemStack item, EquipmentSlot hand) {
        PlayerInteractEvent e = mock(PlayerInteractEvent.class);
        when(e.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(e.getClickedBlock()).thenReturn(b);
        when(e.getItem()).thenReturn(item);
        when(e.getHand()).thenReturn(hand);
        when(e.getPlayer()).thenReturn(screen.player);
        screen.withServer(() -> listener.onUse(e));
        return e;
    }

    @Test
    void rightClickOpensTheBoardInsteadOfTheLectern() {
        placed.put(block, "tablero");
        verify(use(plain, null, EquipmentSlot.HAND), never()).setCancelled(true);
        verify(screen.player, never()).openInventory(any(Inventory.class));
        verify(use(block, Stacks.plain(Material.WRITTEN_BOOK, 1), EquipmentSlot.OFF_HAND)).setCancelled(true);
        verify(screen.player, never()).openInventory(any(Inventory.class)); // la otra mano no lo abre dos veces
        verify(use(block, Stacks.plain(Material.WRITTEN_BOOK, 1), EquipmentSlot.HAND)).setCancelled(true);
        assertInstanceOf(BoardMenu.class, screen.current());
    }

    @Test
    void sneakingWithABlockPlacesIt() {
        placed.put(block, "tablero");
        when(screen.player.isSneaking()).thenReturn(true);
        verify(use(block, Stacks.plain(Material.STONE, 1), EquipmentSlot.HAND), never()).setCancelled(true);
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
    }

    @Test
    void aBoardThatIsNotInTheFileSaysSo() {
        placed.put(block, "perdido");
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
        verify(screen.lang).send(screen.player, "command.unknown_board", "board", "borrado");
    }

    /** Quitado de items.yml: un atril normal, y vuelve a ser el tablero si el objeto vuelve. */
    @Test
    void anItemNoLongerInTheFileIsAPlainBlock() {
        placed.put(block, "tablero");
        screen.own = Settings.items("");
        verify(use(block, null, EquipmentSlot.HAND), never()).setCancelled(true);
        BlockBurnEvent fire = mock(BlockBurnEvent.class);
        when(fire.getBlock()).thenReturn(block);
        listener.onBurn(fire);
        verify(fire, never()).setCancelled(true);
        screen.own = Settings.items(ITEMS);
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
        screen.own = Settings.items("");
        verify(destroy(block), never()).setDropItems(false);
        assertEquals(Optional.empty(), placed.at(block));
    }

    @Test
    void onlyALitCampCounts() {
        Block fire = chunks.block(5, 64, 5, Material.CAMPFIRE);
        Lightable data = mock(Lightable.class);
        when(fire.getBlockData()).thenReturn(data);
        Location near = new Location(chunks.world, 0, 64, 0);
        placed.put(block, "tablero");
        assertFalse(listener.camp(near, 48));
        placed.put(fire, "campamento");
        assertFalse(listener.camp(near, 48));
        when(data.isLit()).thenReturn(true);
        assertTrue(listener.camp(near, 48));
        assertFalse(listener.camp(near, 5));
    }
}
