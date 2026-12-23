package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.fakes.FakeChunks;
import com.sack.rpgroll.traders.fakes.FakeShops;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.listener.BlockListener;
import com.sack.rpgroll.traders.stall.Stall;
import com.sack.rpgroll.traders.stall.StallService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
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
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** El tablero y el campamento, puestos en el mundo. Está en este paquete por Screen. */
class BlockListenerTest {

    static final String ITEMS = """
            items:
              tablero: { kind: BOARD, material: LECTERN, board: campo }
              perdido: { kind: BOARD, material: LECTERN, board: borrado }
              campamento: { kind: CAMP, material: CAMPFIRE }
              moneda: { kind: PLAIN, material: GOLD_BLOCK }
              puesto: { kind: POST, material: BARREL }
              cofre: { kind: CHEST, material: BARREL, name: "&6Cofre comercial" }
            """;

    final Screen screen = new Screen(BoardMenuTest.YAML);
    final FakeChunks chunks = new FakeChunks();
    final PlacedBlocks placed = new PlacedBlocks();
    final StallService stalls = screen.stalls;
    final BlockListener listener = new BlockListener(screen.services, placed, stalls);
    final Block block = chunks.block(0, 64, 0, Material.LECTERN);
    final Block plain = chunks.block(1, 64, 0, Material.LECTERN);

    BlockListenerTest() {
        screen.own = Settings.items(ITEMS);
        when(screen.player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(stalls.refuse(any())).thenReturn(Optional.empty());
        when(stalls.at(any())).thenReturn(Optional.empty());
        when(stalls.ofChest(any())).thenReturn(Optional.empty());
        when(stalls.refuseChest(any(), any())).thenReturn(Optional.empty());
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

    /** Un puesto en {@code block}, de ese jugador. */
    Stall stall(UUID owner) {
        Stall stall = new Stall(UUID.randomUUID(), owner, null, "world", 0, 64, 0, 0);
        placed.put(block, "puesto");
        when(stalls.at(block)).thenReturn(Optional.of(stall));
        return stall;
    }

    @Test
    void aStallIsPlacedWhereItsOwnerLooks() {
        when(screen.player.getLocation()).thenReturn(new Location(chunks.world, 0, 64, -2, 90, 0));
        verify(place(Stacks.own(Material.BARREL, "puesto", 1), true), never()).setCancelled(true);
        verify(stalls).place(screen.player, block, 90);
        assertEquals(Optional.of("puesto"), placed.at(block));
        place(Stacks.own(Material.LECTERN, "tablero", 1), true);
        verify(stalls).place(any(), any(), anyFloat());
    }

    @Test
    void aStallThatCannotBePlacedSaysWhy() {
        when(stalls.max()).thenReturn(2);
        when(stalls.refuse(screen.player)).thenReturn(Optional.of("stall.too_many"));
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        ItemStack item = Stacks.own(Material.BARREL, "puesto", 1);
        when(e.getItemInHand()).thenReturn(item);
        when(e.getPlayer()).thenReturn(screen.player);
        listener.onPlace(e);
        verify(e).setCancelled(true);
        verify(screen.lang).send(screen.player, "stall.too_many", "max", 2);
    }

    BlockBreakEvent tryToBreak() {
        BlockBreakEvent e = mock(BlockBreakEvent.class);
        when(e.getBlock()).thenReturn(block);
        when(e.getPlayer()).thenReturn(screen.player);
        listener.onBreaking(e);
        return e;
    }

    @Test
    void onlyItsOwnerAndTheAdminsBreakAStall() {
        stall(new UUID(0, 9));
        verify(tryToBreak()).setCancelled(true);
        verify(screen.lang).send(screen.player, "stall.not_yours");
        when(screen.player.hasPermission("rpgtraders.admin.stalls")).thenReturn(true);
        verify(tryToBreak(), never()).setCancelled(true);
        when(screen.player.hasPermission("rpgtraders.admin.stalls")).thenReturn(false);
        stall(Screen.ANA);
        verify(tryToBreak(), never()).setCancelled(true);
    }

    @Test
    void breakingAStallEndsItAndGivesTheItemBack() {
        Stall stall = stall(Screen.ANA);
        destroy(block);
        verify(stalls).remove(stall);
        verify(chunks.world).dropItemNaturally(any(Location.class),
                argThat((ItemStack i) -> OwnItems.id(i).equals(Optional.of("puesto"))));
    }

    @Test
    void rightClickOnAStallOpensItsShop() {
        FakeShops shops = new FakeShops();
        when(stalls.shops()).thenReturn(shops);
        Stall stall = new Stall(UUID.randomUUID(), new UUID(0, 9), shops.add(new UUID(0, 9), "Panes"), "world", 0, 64, 0, 0);
        placed.put(block, "puesto");
        when(stalls.at(block)).thenReturn(Optional.of(stall));
        verify(use(block, null, EquipmentSlot.OFF_HAND)).setCancelled(true);
        verify(screen.player, never()).openInventory(any(Inventory.class));
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
        assertInstanceOf(StallMenu.class, screen.current());
    }

    /** Es un barril: sin esto se abriría, y las tolvas meterían cosas que nadie puede sacar. */
    @Test
    void theBarrelOfAStallIsNotABarrel() {
        stall(new UUID(0, 9));
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
        Inventory barrel = mock(Inventory.class);
        Inventory other = mock(Inventory.class);
        when(barrel.getLocation()).thenReturn(new Location(chunks.world, 0, 64, 0));
        when(other.getLocation()).thenReturn(new Location(chunks.world, 1, 64, 0));
        when(chunks.world.getBlockAt(any(Location.class))).thenAnswer(i ->
                i.<Location>getArgument(0).getBlockX() == 0 ? block : plain);
        for (boolean in : List.of(true, false)) {
            InventoryMoveItemEvent hopper = mock(InventoryMoveItemEvent.class);
            when(hopper.getSource()).thenReturn(in ? other : barrel);
            when(hopper.getDestination()).thenReturn(in ? barrel : other);
            listener.onHopper(hopper);
            verify(hopper).setCancelled(true);
        }
        InventoryMoveItemEvent elsewhere = mock(InventoryMoveItemEvent.class);
        when(elsewhere.getSource()).thenReturn(other);
        when(elsewhere.getDestination()).thenReturn(mock(Inventory.class)); // sin sitio: el de un plugin
        listener.onHopper(elsewhere);
        verify(elsewhere, never()).setCancelled(true);
    }

    /** {@code block} es el cofre del puesto de ese jugador. */
    Stall chest(UUID owner) {
        Stall stall = new Stall(UUID.randomUUID(), owner, null, "world", 1, 64, 0, 0, BlockFace.WEST);
        placed.put(block, "cofre");
        when(stalls.ofChest(block)).thenReturn(Optional.of(stall));
        return stall;
    }

    @Test
    void aChestIsPlacedNextToItsStallOrNotAtAll() {
        ItemStack item = Stacks.own(Material.BARREL, "cofre", 1);
        verify(place(item, true), never()).setCancelled(true);
        verify(stalls).placeChest(screen.player, block);
        assertEquals(Optional.of("cofre"), placed.at(block));
        when(stalls.refuseChest(screen.player, block)).thenReturn(Optional.of("stall.chest_where"));
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(item);
        when(e.getPlayer()).thenReturn(screen.player);
        when(e.getBlockPlaced()).thenReturn(block);
        listener.onPlace(e);
        verify(e).setCancelled(true);
        verify(screen.lang).send(screen.player, "stall.chest_where");
    }

    @Test
    void onlyItsOwnerOpensAndBreaksAChest() {
        chest(new UUID(0, 9));
        verify(use(block, null, EquipmentSlot.HAND)).setCancelled(true);
        verify(screen.lang).send(screen.player, "stall.not_yours");
        verify(tryToBreak()).setCancelled(true);
        chest(Screen.ANA);
        verify(use(block, null, EquipmentSlot.HAND), never()).setCancelled(true); // se abre como el barril que es
        verify(tryToBreak(), never()).setCancelled(true);
        chest(new UUID(0, 9));
        when(screen.player.hasPermission("rpgtraders.admin.stalls")).thenReturn(true);
        verify(use(block, null, EquipmentSlot.HAND), never()).setCancelled(true);
        verify(tryToBreak(), never()).setCancelled(true);
    }

    /** Abre el inventario de ese bloque, o el de un plugin si es null. */
    InventoryOpenEvent open(Block b) {
        Inventory inside = mock(Inventory.class);
        Location at = b == null ? null : new Location(chunks.world, b.getX(), 64, 0);
        when(inside.getLocation()).thenReturn(at);
        when(chunks.world.getBlockAt(any(Location.class))).thenAnswer(i ->
                i.<Location>getArgument(0).getBlockX() == 0 ? block : plain);
        InventoryOpenEvent e = mock(InventoryOpenEvent.class);
        when(e.getInventory()).thenReturn(inside);
        when(e.getPlayer()).thenReturn(screen.player);
        listener.onOpen(e);
        return e;
    }

    /** Sigue siendo su barril, con sus tolvas: solo cambia el título, que lleva el dibujo. */
    @Test
    void aChestIsDrawnOnlyForThoseWhoSeeTheMenus() {
        chest(Screen.ANA);
        try {
            when(screen.player.hasResourcePack()).thenReturn(true);
            TradersMenus.register("", true);
            verify(open(block), never()).titleOverride(any());

            TradersMenus.register("auto", true);
            ArgumentCaptor<Component> title = ArgumentCaptor.forClass(Component.class);
            verify(open(block)).titleOverride(title.capture());
            assertEquals(Key.key("rpgroll_traders", "menus/stall_chest"), title.getValue().children().getFirst().font());
            assertTrue(PlainTextComponentSerializer.plainText().serialize(title.getValue()).contains("stall.title [name, Cofre comercial]"));
            verify(open(plain), never()).titleOverride(any());
            verify(open(null), never()).titleOverride(any());

            when(screen.player.hasResourcePack()).thenReturn(false);
            verify(open(block), never()).titleOverride(any());
            TradersMenus.register("otro:menus", true); // el del servidor lo tienen todos
            verify(open(block)).titleOverride(any());
        } finally {
            TradersMenus.register("", false);
        }
    }

    @Test
    void breakingAChestDropsWhatItHoldsAndItself() {
        Stall stall = chest(Screen.ANA);
        ItemStack bread = Stacks.plain(Material.BREAD, 10);
        Container barrel = mock(Container.class);
        Inventory inside = mock(Inventory.class);
        when(block.getState(false)).thenReturn(barrel);
        when(barrel.getInventory()).thenReturn(inside);
        when(inside.getContents()).thenReturn(new ItemStack[]{bread, null});
        when(screen.player.getGameMode()).thenReturn(GameMode.CREATIVE); // en creativo no da el cofre, pero lo de dentro sí
        destroy(block);
        verify(chunks.world).dropItemNaturally(any(Location.class), argThat((ItemStack i) -> i == bread));
        verify(inside).clear();
        verify(stalls).removeChest(stall);
        when(screen.player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        chest(Screen.ANA);
        destroy(block);
        verify(chunks.world).dropItemNaturally(any(Location.class),
                argThat((ItemStack i) -> OwnItems.id(i).equals(Optional.of("cofre"))));
    }

    /** Aunque la dueña sea ella: quedaría un cofre suelto. */
    @Test
    void aStallWithItsChestOnIsNotBroken() {
        placed.put(block, "puesto");
        when(stalls.at(block)).thenReturn(Optional.of(
                new Stall(UUID.randomUUID(), Screen.ANA, null, "world", 0, 64, 0, 0, BlockFace.UP)));
        verify(tryToBreak()).setCancelled(true);
        verify(screen.lang).send(screen.player, "stall.chest_first");
    }

    @Test
    void aHopperFillsAChestButDoesNotEmptyIt() {
        chest(Screen.ANA);
        Inventory chest = mock(Inventory.class);
        Inventory other = mock(Inventory.class);
        when(chest.getLocation()).thenReturn(new Location(chunks.world, 0, 64, 0));
        when(other.getLocation()).thenReturn(new Location(chunks.world, 1, 64, 0));
        when(chunks.world.getBlockAt(any(Location.class))).thenAnswer(i ->
                i.<Location>getArgument(0).getBlockX() == 0 ? block : plain);
        for (boolean in : List.of(true, false)) {
            InventoryMoveItemEvent hopper = mock(InventoryMoveItemEvent.class);
            when(hopper.getSource()).thenReturn(in ? other : chest);
            when(hopper.getDestination()).thenReturn(in ? chest : other);
            listener.onHopper(hopper);
            verify(hopper, in ? never() : org.mockito.Mockito.times(1)).setCancelled(true);
        }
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
