package com.sack.rpgroll.traders.stall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.economy.shop.PlayerShop;
import com.sack.rpgroll.economy.shop.ShopListing;
import com.sack.rpgroll.economy.shop.ShopManager;
import com.sack.rpgroll.economy.shop.ShopStore;
import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.fakes.FakeChunks;
import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** El cofre comercial con una tienda de Economy de verdad: cada unidad está en el cofre o en la tienda, nunca en los dos. */
class StallChestsTest {

    static final int MAX = 3456;

    final ShopStore disk = mock(ShopStore.class);
    final ShopManager manager = new ShopManager(disk, null, null);
    final PlayerShop shop = manager.create(new UUID(0, 1), "Panes", "gold");
    final FakeChunks chunks = new FakeChunks();
    final PlacedBlocks placed = new PlacedBlocks();
    final Block block = chunks.block(1, 64, 0, Material.BARREL);
    final Inventory chest = mock(Inventory.class);
    ItemStack[] contents = new ItemStack[27];
    final StallService stalls = mock(StallService.class);
    boolean ready = true;
    final StallChests chests = new StallChests(stalls, () -> MAX, placed, name -> name.equals("world") ? chunks.world : null);
    Stall stall = new Stall(UUID.randomUUID(), new UUID(0, 1), shop.id(), "world", 0, 64, 0, 0, BlockFace.EAST);

    StallChestsTest() {
        placed.put(block, "cofre_comercial");
        Container barrel = mock(Container.class);
        when(block.getState(false)).thenReturn(barrel);
        when(barrel.getInventory()).thenReturn(chest);
        when(chest.getContents()).thenAnswer(i -> contents);
        doAnswer(i -> contents = i.getArgument(0)).when(chest).setContents(any());
        when(stalls.shops()).thenReturn(new EconomyShops(() -> ready, () -> manager, () -> null));
        when(stalls.all()).thenAnswer(i -> List.of(stall));
    }

    ShopListing sells(Material type, int stock) {
        ItemStack unit = Stacks.plain(type, 1);
        when(unit.asOne()).thenReturn(unit);
        ShopListing l = new ShopListing(unit, type.name(), 5, stock);
        shop.listings().add(l);
        return l;
    }

    void holds(ItemStack... stacks) {
        contents = Arrays.copyOf(stacks, 27);
    }

    int held(Material type) {
        return Arrays.stream(contents).filter(Objects::nonNull).filter(s -> s.getType() == type).mapToInt(ItemStack::getAmount).sum();
    }

    @Test
    void whatTheShopAlreadySellsGoesToIt() {
        ShopListing bread = sells(Material.BREAD, 20);
        holds(Stacks.plain(Material.BREAD, 10), Stacks.plain(Material.STONE, 5), Stacks.plain(Material.BREAD, 3));
        chests.tick();
        assertEquals(33, bread.stock());
        assertEquals(0, held(Material.BREAD));
        assertEquals(5, held(Material.STONE), "lo que no tiene línea no se pone a la venta");
        assertEquals(1, shop.listings().size());
        verify(disk, times(2)).save(shop); // al crearla y una sola vez ahora
        chests.tick();
        verify(disk, times(2)).save(shop);
    }

    @Test
    void anItemWithAnotherNameIsAnotherItem() {
        ShopListing bread = sells(Material.BREAD, 20);
        holds(Stacks.renamed(Material.BREAD, 4));
        chests.tick();
        assertEquals(20, bread.stock());
        assertEquals(4, held(Material.BREAD));
    }

    @Test
    void theLineFillsUpToTheLimit() {
        ShopListing bread = sells(Material.BREAD, MAX - 16);
        holds(Stacks.plain(Material.BREAD, 64));
        chests.tick();
        assertEquals(MAX, bread.stock());
        assertEquals(48, held(Material.BREAD));
        chests.tick();
        assertEquals(48, held(Material.BREAD), "llena, no entra más");
        bread.addStock(500); // su dueño puede pasarse a mano
        chests.tick();
        assertEquals(MAX + 500, bread.stock());
        assertEquals(48, held(Material.BREAD));
    }

    @Test
    void aClosedShopIsRestockedAndAnUnlimitedLineIsNot() {
        shop.setOpen(false);
        ShopListing bread = sells(Material.BREAD, 0);
        ShopListing free = sells(Material.STONE, -1);
        holds(Stacks.plain(Material.BREAD, 7), Stacks.plain(Material.STONE, 9));
        chests.tick();
        assertEquals(7, bread.stock());
        assertEquals(-1, free.stock());
        assertEquals(9, held(Material.STONE));
    }

    @Test
    void withoutAShopNothingMoves() {
        ShopListing bread = sells(Material.BREAD, 20);
        holds(Stacks.plain(Material.BREAD, 10));
        ready = false;
        chests.tick();
        ready = true;
        chunks.unloaded.add("0,0");
        chests.tick();
        chunks.unloaded.clear();
        stall = stall.with((UUID) null);
        chests.tick();
        manager.delete(shop.id());
        stall = stall.with(shop.id());
        chests.tick();
        assertEquals(10, held(Material.BREAD));
        assertEquals(20, bread.stock());
    }

    /** Ni aunque el disco falle a medias. */
    @Test
    void aFailedSaveDuplicatesNothing() {
        ShopListing bread = sells(Material.BREAD, 20);
        holds(Stacks.plain(Material.BREAD, 10));
        doThrow(new IllegalStateException("disco")).when(disk).save(shop);
        assertThrows(IllegalStateException.class, chests::tick);
        assertEquals(30, bread.stock() + held(Material.BREAD));
    }

    @Test
    void aChestThatVanishedIsForgotten() {
        when(block.getType()).thenReturn(Material.AIR);
        chests.tick();
        verify(stalls).removeChest(stall);
    }

    /** Romperlo con los objetos apagados se llevaría también lo de dentro. */
    @Test
    void spillingDropsEverythingOnce() {
        ItemStack bread = Stacks.plain(Material.BREAD, 10);
        holds(null, bread);
        StallChests.spill(block);
        verify(chunks.world).dropItemNaturally(any(Location.class), argThat((ItemStack i) -> i == bread));
        verify(chest).clear();
        Block plain = chunks.block(5, 64, 0, Material.STONE);
        StallChests.spill(plain);
        verify(chunks.world, times(1)).dropItemNaturally(any(), any());
        verify(chest, never()).setContents(null);
        assertNull(plain.getState(false));
    }
}
