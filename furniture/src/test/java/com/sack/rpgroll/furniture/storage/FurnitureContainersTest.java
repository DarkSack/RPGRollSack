package com.sack.rpgroll.furniture.storage;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.common.block.ItemContainerEvent.Change;
import com.sack.rpgroll.furniture.core.FurnitureDefinition;
import com.sack.rpgroll.furniture.function.FurnitureFunctions;
import com.sack.rpgroll.furniture.placed.BlockKey;
import com.sack.rpgroll.furniture.placed.FurnitureService;
import com.sack.rpgroll.furniture.placed.PlacedFurniture;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Los almacenes de los muebles, vistos desde otro plugin. */
class FurnitureContainersTest {

    private final FakeItems items = new FakeItems();
    private final StorageService storage = new StorageService(items.codec);
    private final FurnitureService service = mock(FurnitureService.class);
    private final Map<Block, PlacedFurniture> placed = new HashMap<>();
    private final List<HumanEntity> viewers = new ArrayList<>();
    private final List<ItemContainerEvent> events = new ArrayList<>();
    private final FurnitureContainers containers = new FurnitureContainers(service, storage, events::add);
    private final Player owner = player();
    private final Player other = player();
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void server() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.createInventory(any(InventoryHolder.class), anyInt(), any(net.kyori.adventure.text.Component.class)))
                .thenAnswer(i -> items.inventory(i.getArgument(0), i.getArgument(1), viewers));
        when(service.at(any())).thenAnswer(i -> Optional.ofNullable(placed.get(i.<Block>getArgument(0))));
        when(service.canRemove(any(), any())).thenReturn(FurnitureService.RemoveResult.OK);
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    private static Player player() {
        Player p = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(p.getUniqueId()).thenReturn(id);
        return p;
    }

    /** Un mueble de dos bloques con esas funciones; lo que guarda queda en su PDC falso. */
    private PlacedFurniture furniture(FurnitureFunctions functions, Block... cells) {
        PlacedFurniture f = mock(PlacedFurniture.class);
        byte[][] pdc = new byte[1][];
        ItemDisplay display = mock(ItemDisplay.class);
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(display.getPersistentDataContainer()).thenReturn(data);
        when(f.display()).thenReturn(display);
        when(f.uuid()).thenReturn(UUID.randomUUID());
        when(f.valid()).thenReturn(true);
        UUID who = owner.getUniqueId();
        when(f.owner()).thenReturn(who);
        when(f.ownedBy(who)).thenReturn(true);
        when(f.anchor()).thenReturn(cells[0]);
        when(f.storage()).thenAnswer(i -> pdc[0]);
        doAnswer(i -> pdc[0] = i.getArgument(0)).when(f).storage(any());
        List<BlockKey> keys = new ArrayList<>();
        for (Block b : cells) {
            BlockKey k = mock(BlockKey.class);
            when(k.block()).thenReturn(b);
            keys.add(k);
            placed.put(b, f);
        }
        when(f.barriers()).thenReturn(keys);
        FurnitureDefinition def = mock(FurnitureDefinition.class);
        when(def.functions()).thenReturn(functions);
        when(def.displayName(any())).thenReturn("Armario");
        when(service.definition(f)).thenReturn(Optional.of(def));
        return f;
    }

    private static FurnitureFunctions storing(boolean ownerOnly) {
        return new FurnitureFunctions(null, new FurnitureFunctions.Storage(3, "", ownerOnly), null, null, null, null, null, null, List.of());
    }

    private static FurnitureFunctions trash() {
        return new FurnitureFunctions(null, null, null, null, null, null, new FurnitureFunctions.Trash(1, ""), null, List.of());
    }

    @Test
    void everyBlockOfItIsTheSameContainer() {
        Block a = mock(Block.class);
        Block b = mock(Block.class);
        furniture(storing(true), a, b);
        ItemContainer one = containers.at(a).orElseThrow();
        assertEquals(a, containers.at(b).orElseThrow().anchor());
        assertEquals(List.of(a, b), one.cells());
        assertEquals(27, one.slots());
        assertSame(placed.get(a).display().getPersistentDataContainer(), one.data(), "los del mueble, que se guardan con lo de dentro");
    }

    @Test
    void whatDoesNotStoreIsNotOne() {
        Block none = mock(Block.class);
        Block bin = mock(Block.class);
        furniture(FurnitureFunctions.NONE, none);
        furniture(trash(), bin);
        assertTrue(containers.at(none).isEmpty());
        assertTrue(containers.at(bin).isEmpty());
        assertTrue(containers.at(mock(Block.class)).isEmpty());
    }

    @Test
    void whatIsPutAndTakenIsSavedInItAtOnce() {
        Block a = mock(Block.class);
        PlacedFurniture f = furniture(storing(true), a);
        ItemContainer c = containers.at(a).orElseThrow();
        assertEquals(100, c.insert(items.of(Material.STONE, 100), true));
        assertNull(f.storage(), "probar no guarda nada");
        assertEquals(100, c.insert(items.of(Material.STONE, 100), false));
        assertEquals(64, items.codec.decode(f.storage())[0].getAmount());
        assertEquals(30, c.take(0, 30));
        assertEquals(34, items.codec.decode(f.storage())[0].getAmount());
        assertEquals(34, c.amount(0));
        assertEquals(1, c.item(0).getAmount());
        assertEquals(34, c.take(0, 99));
        assertEquals(36, c.take(1, 64));
        assertNull(f.storage(), "vacío no guarda nada");
        assertEquals(0, c.take(0, 1));
    }

    @Test
    void onlyWhatFitsGoesIn() {
        Block a = mock(Block.class);
        furniture(storing(true), a);
        ItemContainer c = containers.at(a).orElseThrow();
        assertEquals(27 * 64, c.insert(items.of(Material.STONE, 5_000), true));
        assertEquals(27 * 64, c.insert(items.of(Material.STONE, 5_000), false));
        assertEquals(0, c.insert(items.of(Material.DIRT, 1), false));
    }

    @Test
    void whoIsLookingSeesItAndClosingGivesNothingBack() {
        Block a = mock(Block.class);
        PlacedFurniture f = furniture(storing(true), a);
        ItemContainer c = containers.at(a).orElseThrow();
        c.insert(items.of(Material.STONE, 64), false);
        Inventory[] seen = new Inventory[1];
        when(owner.openInventory(any(Inventory.class))).thenAnswer(i -> {
            seen[0] = i.getArgument(0);
            viewers.add(owner);
            return null;
        });
        storage.open(owner, f, service.definition(f).orElseThrow());
        assertEquals(40, containers.at(a).orElseThrow().take(0, 40));
        assertEquals(24, seen[0].getItem(0).getAmount());
        storage.onClose(seen[0], owner);
        assertEquals(24, items.codec.decode(f.storage())[0].getAmount());
        assertEquals(24, containers.at(a).orElseThrow().amount(0));
    }

    @Test
    void aStorageWithFewerRowsAfterAReloadIsReadAgain() {
        Block a = mock(Block.class);
        PlacedFurniture f = furniture(storing(true), a);
        containers.at(a).orElseThrow().insert(items.of(Material.STONE, 64), false);
        FurnitureDefinition smaller = mock(FurnitureDefinition.class);
        when(smaller.functions()).thenReturn(new FurnitureFunctions(null, new FurnitureFunctions.Storage(1, "", true), null, null, null,
                null, null, null, List.of()));
        when(smaller.displayName(any())).thenReturn("Armario");
        when(service.definition(f)).thenReturn(Optional.of(smaller));
        ItemContainer c = containers.at(a).orElseThrow();
        assertEquals(9, c.slots());
        assertEquals(64, c.amount(0));
    }

    @Test
    void whatNoLongerFitsFallsOnce() {
        Block a = mock(Block.class);
        PlacedFurniture f = furniture(storing(true), a);
        ItemContainer full = containers.at(a).orElseThrow();
        full.insert(items.of(Material.STONE, 10 * 64), false);
        World world = mock(World.class);
        when(f.display().getWorld()).thenReturn(world);
        FurnitureDefinition smaller = mock(FurnitureDefinition.class);
        when(smaller.functions()).thenReturn(new FurnitureFunctions(null, new FurnitureFunctions.Storage(1, "", true), null, null, null,
                null, null, null, List.of()));
        when(smaller.displayName(any())).thenReturn("Armario");
        when(service.definition(f)).thenReturn(Optional.of(smaller));
        containers.at(a).orElseThrow().slots();
        storage.open(owner, f, smaller);
        verify(world, times(1)).dropItemNaturally(any(), any());
    }

    @Test
    void whoMayUseIt() {
        Block mine = mock(Block.class);
        Block shared = mock(Block.class);
        furniture(storing(true), mine);
        PlacedFurniture open = furniture(storing(false), shared);
        assertTrue(containers.at(mine).orElseThrow().may(owner));
        assertFalse(containers.at(mine).orElseThrow().may(other));
        when(other.hasPermission("rpgroll.furniture.bypass")).thenReturn(true);
        assertTrue(containers.at(mine).orElseThrow().may(other));
        assertTrue(containers.at(shared).orElseThrow().may(other));
        when(service.canRemove(other, open)).thenReturn(FurnitureService.RemoveResult.PROTECTED);
        assertFalse(containers.at(shared).orElseThrow().may(other));
    }

    @Test
    void itTellsWhenOneAppearsAndLeaves() {
        Block a = mock(Block.class);
        PlacedFurniture f = furniture(storing(true), a);
        containers.appeared(f);
        containers.leaving(f, false);
        containers.leaving(f, true);
        assertEquals(List.of(Change.APPEARED, Change.UNLOADED, Change.REMOVED), events.stream().map(ItemContainerEvent::change).toList());
        assertNotNull(events.getFirst().container());
        Block chair = mock(Block.class);
        containers.appeared(furniture(FurnitureFunctions.NONE, chair));
        assertEquals(3, events.size(), "una silla no guarda nada");
    }
}
