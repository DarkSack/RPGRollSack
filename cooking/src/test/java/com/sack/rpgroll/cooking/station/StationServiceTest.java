package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.registry.Fixture;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StationServiceTest {

    private static final ItemRef WHEAT = own("mc:wheat");
    private final World world = new World();

    private Recipe recipe(String id) {
        return world.content.recipe(id).orElseThrow();
    }

    private static Map<ItemRef, Integer> outputs(Station station) {
        return Live.count(station.state().outputs().toArray(ItemStack[]::new));
    }

    @Test
    void cooksFlourFromWheat() {
        Station mill = world.place(StationKind.MILL);
        PlayerInventory bag = Live.inventory(Live.stack(WHEAT, 9), null);
        Player player = world.player(bag);

        assertEquals(3, world.service.enqueue(player, mill, recipe("flour"), 3));
        assertEquals(Map.of(WHEAT, 3), Live.count(bag.getStorageContents()));
        world.run(600);
        assertEquals(Map.of(own("flour"), 6, own("bran"), 3), outputs(mill));

        assertTrue(world.service.take(player, mill, 0, mill.state().revision()));
        assertEquals(Map.of(WHEAT, 3, own("flour"), 6), Live.count(bag.getStorageContents()));
    }

    @Test
    void takesOnlyWhatItCanCook() {
        Station mill = world.place(StationKind.MILL);
        PlayerInventory bag = Live.inventory(Live.stack(WHEAT, 5));
        assertEquals(2, world.service.enqueue(world.player(bag), mill, recipe("flour"), 16));
        assertEquals(Map.of(WHEAT, 1), Live.count(bag.getStorageContents()));
        assertEquals(0, world.service.enqueue(world.player(bag), mill, recipe("flour"), 1));
        assertEquals(0, world.service.enqueue(world.player(bag), mill, recipe("loaf"), 1), "no es de esta estación");
    }

    /** Sin utensilio o con la cola llena no se retira nada. */
    @Test
    void refusedOrdersKeepTheItems() {
        world.content = com.sack.rpgroll.cooking.plan.Bundled.get();
        Station board = world.place(StationKind.BOARD);
        PlayerInventory bag = Live.inventory(Live.stack(own("onion"), 9), Live.stack(own("knife_iron"), 1));
        Player player = world.player(bag);
        assertEquals(0, world.service.enqueue(player, board, recipe("chopped_onion"), 1));
        assertEquals(9, bag.getItem(0).getAmount());

        Station mill = world.place(StationKind.MILL);
        PlayerInventory wheat = Live.inventory(Live.stack(WHEAT, 64));
        for (int i = 0; i < 5; i++) { // la primera empieza enseguida; las otras cuatro llenan la cola
            assertEquals(1, world.service.enqueue(world.player(wheat), mill, recipe("flour"), 1));
        }
        assertEquals(0, world.service.enqueue(world.player(wheat), mill, recipe("flour"), 1));
        assertEquals(54, wheat.getItem(0).getAmount());
    }

    @Test
    void onlyACookingStationMoves() {
        Station mill = world.place(StationKind.MILL);
        world.run(40);
        verify(world.displays, org.mockito.Mockito.never()).animate(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyLong());
        world.service.enqueue(world.player(Live.inventory(Live.stack(WHEAT, 2))), mill, recipe("flour"), 1);
        world.run(40);
        verify(world.displays, org.mockito.Mockito.times(4)).animate(org.mockito.ArgumentMatchers.eq(mill), org.mockito.ArgumentMatchers.anyLong());
        world.service.unload(world.chunk);
        verify(world.displays).hide(mill);
    }

    /** Descargar un mundo entero no avisa chunk por chunk. */
    @Test
    void worldUnloaded() {
        Station mill = world.place(StationKind.MILL);
        world.service.enqueue(world.player(Live.inventory(Live.stack(WHEAT, 2))), mill, recipe("flour"), 1);
        world.run(40);
        world.service.unload(org.mockito.Mockito.mock(org.bukkit.World.class));
        assertEquals(1, world.repository.loaded().size());
        world.service.unload(world.world);
        assertTrue(world.repository.loaded().isEmpty());
        verify(world.displays).hide(mill);
        world.service.load(world.chunk);
        assertTrue(world.service.at(mill.block()).orElseThrow().state().running().done() >= 40);
    }

    /** Un chunk sin estaciones tampoco se queda apuntado: dejaría el mundo en memoria. */
    @Test
    void worldUnloadedWithoutStations() {
        world.service.breakAt(world.place(StationKind.MILL), false);
        assertTrue(world.repository.knows(world.world, 0, 0));
        world.service.unload(world.world);
        assertFalse(world.repository.knows(world.world, 0, 0));
    }

    /** El resultado se enseña al acabar la tanda y al recogerlo, no en cada vuelta. */
    @Test
    void theResultIsShownWhenItChanges() {
        Station mill = world.place(StationKind.MILL);
        PlayerInventory bag = Live.inventory(Live.stack(WHEAT, 2), null, null);
        world.service.enqueue(world.player(bag), mill, recipe("flour"), 1);
        org.mockito.Mockito.clearInvocations(world.displays);
        world.run(4000);
        verify(world.displays, org.mockito.Mockito.atLeastOnce()).showResult(mill);
        org.mockito.Mockito.clearInvocations(world.displays);
        world.run(400);
        verify(world.displays, org.mockito.Mockito.never()).showResult(mill);
        world.service.takeAll(world.player(bag), mill);
        verify(world.displays, org.mockito.Mockito.atLeastOnce()).showResult(mill);
    }

    /** WorldEdit o /setblock: el bloque nuevo manda y lo que había dentro no se pierde. */
    @Test
    void aReplacedStationIsGoneAtFirstTouch() {
        Station mill = world.place(StationKind.MILL);
        mill.state().output(0, Live.stack(own("flour"), 10));
        mill.block().setType(Material.STONE);
        assertTrue(world.service.at(mill.block()).isEmpty());
        assertEquals(Material.STONE, mill.block().getType());
        assertEquals(Map.of(own("flour"), 10, own("mill"), 1), Live.count(world.dropped.toArray(ItemStack[]::new)));
        assertTrue(world.service.at(mill.block()).isEmpty());
        assertEquals(2, world.dropped.size(), "solo una vez");
    }

    @Test
    void placingOverAReplacedStationKeepsWhatItHad() {
        Station mill = world.place(StationKind.MILL);
        mill.state().output(0, Live.stack(own("flour"), 10));
        mill.block().setType(Material.AIR);
        Station oven = world.place(StationKind.OVEN);
        assertEquals(oven, world.service.at(mill.block()).orElseThrow());
        assertEquals(Map.of(own("flour"), 10, own("mill"), 1), Live.count(world.dropped.toArray(ItemStack[]::new)));
    }

    @Test
    void fullBagLeavesTheRest() {
        Station mill = world.place(StationKind.MILL);
        mill.state().output(0, Live.stack(own("flour"), 10));
        PlayerInventory bag = Live.inventory(Live.stack(own("flour"), 60));
        Player player = world.player(bag);
        assertTrue(world.service.take(player, mill, 0, mill.state().revision()));
        assertEquals(64, bag.getItem(0).getAmount());
        assertEquals(Map.of(own("flour"), 6), outputs(mill));
        assertFalse(world.service.take(player, mill, 0, mill.state().revision()));
        assertTrue(world.dropped.isEmpty());
    }

    @Test
    void cancelGivesBack() {
        Station mill = world.place(StationKind.MILL);
        PlayerInventory bag = Live.inventory(Live.stack(WHEAT, 64), null);
        Player player = world.player(bag);
        world.service.enqueue(player, mill, recipe("flour"), 16);
        assertTrue(world.service.cancel(player, mill, 0));
        assertEquals(Map.of(WHEAT, 62), Live.count(bag.getStorageContents()), "la que está en marcha se queda");
    }

    @Test
    void fillsFromTheBag() {
        Station pot = world.place(StationKind.POT);
        PlayerInventory bag = Live.inventory(Live.stack(own("mc:water_bucket"), 1), Live.stack(own("mc:milk_bucket"), 1),
                Live.stack(own("mc:coal"), 3), Live.stack(own("mc:egg"), 1));
        Player player = world.player(bag);
        assertTrue(world.service.insert(player, pot, 0));
        assertTrue(world.service.insert(player, pot, 1));
        assertFalse(world.service.insert(player, pot, 2), "la olla no quema combustible");
        assertFalse(world.service.insert(player, pot, 3));
        assertEquals(3, pot.state().water());
        assertEquals(3, pot.state().milk());
        assertEquals(own("mc:bucket"), Live.ref(bag.getItem(0)));

        pot.state().water(10);
        bag.setItem(0, Live.stack(own("mc:water_bucket"), 1));
        assertFalse(world.service.insert(player, pot, 0), "un cubo entra entero o no entra");

        Station oven = world.place(StationKind.OVEN);
        assertTrue(world.service.insert(player, oven, 2));
        assertEquals(1600, oven.state().fuel());
        assertEquals(2, bag.getItem(2).getAmount());
    }

    @Test
    void swapsUtensils() {
        Station board = world.place(StationKind.BOARD);
        board.state().utensil(Live.stack(own("knife_stone"), 1));
        world.content = com.sack.rpgroll.cooking.plan.Bundled.get();
        PlayerInventory bag = Live.inventory(Live.stack(own("knife_iron"), 1), Live.stack(own("ladle"), 1), null);
        Player player = world.player(bag);
        assertTrue(world.service.insert(player, board, 0));
        assertEquals(own("knife_iron"), Live.ref(board.state().utensil()));
        assertEquals(own("knife_stone"), Live.ref(bag.getItem(0)));
        assertFalse(world.service.insert(player, board, 1), "la tabla no usa cucharón");
        assertTrue(world.service.takeUtensil(player, board));
        assertNull(board.state().utensil());
        assertEquals(own("knife_iron"), Live.ref(bag.getItem(2)));
    }

    @Test
    void sinkFillsForFree() {
        Station sink = world.place(StationKind.SINK);
        PlayerInventory bag = Live.inventory(Live.stack(own("mc:bucket"), 1), null);
        assertTrue(world.service.insert(world.player(bag), sink, 0));
        assertEquals(own("mc:water_bucket"), Live.ref(bag.getItem(0)));
    }

    /** Un montón de cubos en un solo hueco: el lleno necesita sitio. */
    @Test
    void exchangeNeedsRoom() {
        Station sink = world.place(StationKind.SINK);
        PlayerInventory full = Live.inventory(Live.stack(own("mc:bucket"), 5));
        assertFalse(world.service.insert(world.player(full), sink, 0));
        PlayerInventory room = Live.inventory(Live.stack(own("mc:bucket"), 5), null);
        assertTrue(world.service.insert(world.player(room), sink, 0));
        assertEquals(Map.of(own("mc:bucket"), 4, own("mc:water_bucket"), 1), Live.count(room.getStorageContents()));
    }

    @Test
    void refusesFarAwayProtectedAndWithoutPermission() {
        Station mill = world.place(StationKind.MILL);
        Player far = world.player(Live.inventory(Live.stack(WHEAT, 9)));
        when(far.getLocation()).thenReturn(new Location(world.world, 9, 64, 0));
        assertEquals(0, world.service.enqueue(far, mill, recipe("flour"), 1));

        Player player = world.player(Live.inventory(Live.stack(WHEAT, 9)));
        world.protectedLand = true;
        assertEquals(0, world.service.enqueue(player, mill, recipe("flour"), 1));
        world.protectedLand = false;
        when(player.hasPermission("rpgcooking.use")).thenReturn(false);
        assertEquals(0, world.service.enqueue(player, mill, recipe("flour"), 1));
    }

    /** Lo empezado se devuelve en crudo: si soltara el plato, romper la olla sería cocinar al instante. */
    @Test
    void breakingDropsEverythingOnce() {
        Station mill = world.place(StationKind.MILL);
        Block block = mill.block();
        world.service.enqueue(world.player(Live.inventory(Live.stack(WHEAT, 6))), mill, recipe("flour"), 3);
        mill.state().output(8, Live.stack(own("salt"), 2));
        world.run(20);
        world.service.breakAt(mill, true);
        world.service.breakAt(mill, true);
        assertEquals(Map.of(WHEAT, 6, own("salt"), 2, own("mill"), 1), Live.count(world.dropped.toArray(ItemStack[]::new)));
        assertEquals(Material.AIR, block.getType());
        assertTrue(world.saved.isEmpty());
        assertTrue(world.service.at(block).isEmpty());
        assertEquals(0, world.service.enqueue(world.player(Live.inventory(Live.stack(WHEAT, 6))), mill, recipe("flour"), 1));
    }

    @Test
    void viewersSeeChangesAndTheEnd() {
        Station mill = world.place(StationKind.MILL);
        StationService.Viewer viewer = mock(StationService.Viewer.class);
        world.service.watch(mill, world.player(Live.inventory()), viewer);
        world.service.enqueue(world.player(Live.inventory(Live.stack(WHEAT, 2))), mill, recipe("flour"), 1);
        verify(viewer, org.mockito.Mockito.atLeastOnce()).changed();
        world.service.breakAt(mill, false);
        verify(viewer).gone();
    }

    /** Lo que se ve: encendida solo mientras de verdad cocina. */
    @Test
    void lightsUpWhileCooking() {
        Station pot = world.place(StationKind.POT);
        pot.state().water(12);
        world.heat = Heat.NONE;
        PlayerInventory bag = Live.inventory(Live.stack(own("mc:sugar"), 4));
        assertEquals(1, world.service.enqueue(world.player(bag), pot, recipe("refined_sugar"), 1));
        world.run(20);
        assertFalse(pot.lit());
        world.heat = Heat.LOW;
        world.run(20);
        assertTrue(pot.lit());
        verify(world.displays, org.mockito.Mockito.times(2)).show(pot); // al ponerla y al encenderse
        world.run(600);
        assertFalse(pot.lit());
        assertEquals(Map.of(own("refined_sugar"), 3), outputs(pot));
        assertEquals(1, IntStream.range(0, 9).filter(i -> pot.state().outputs().get(i) != null).count());
    }

    /** Un ítem que no se deja crear para su estación, y ninguna más. */
    @Test
    void oneFailingStationDoesNotStopTheRest() {
        for (int x = 0; x < 4; x++) {
            Station mill = world.service.place(world.player(Live.inventory()), world.block(x, 64, 0), StationKind.MILL);
            assertEquals(2, world.service.enqueue(world.player(Live.inventory(Live.stack(own("mc:wheat"), 64))), mill, recipe("flour"), 2));
        }
        Station bad = world.service.at(world.block(1, 64, 0)).orElseThrow();
        when(bad.block().getRelative(BlockFace.DOWN)).thenThrow(new IllegalStateException("prueba"));
        world.run(100);
        for (int x : new int[]{0, 2, 3}) {
            assertEquals(100, world.service.at(world.block(x, 64, 0)).orElseThrow().state().running().done());
        }
        world.service.close();
        world.service.unload(world.chunk);
    }

    /** Un menú que se quedó abierto durante una recarga no encarga al precio de antes. */
    @Test
    void refusesARecipeThatChanged() {
        Station mill = world.place(StationKind.MILL);
        Recipe old = recipe("flour").withParts(List.of(new Part(List.of(own("mc:wheat")), 1)));
        assertEquals(0, world.service.enqueue(world.player(Live.inventory(Live.stack(own("mc:wheat"), 64))), mill, old, 2));
    }

    /** La receta sigue, pero ahora cuesta otra cosa: lo encargado vuelve. */
    @Test
    void changedCostGivesTheQueueBack(@TempDir Path folder) throws Exception {
        Station mill = world.place(StationKind.MILL);
        world.service.enqueue(world.player(Live.inventory(Live.stack(own("mc:wheat"), 64))), mill, recipe("flour"), 3);
        world.content = Fixture.load(folder, "ingredients/a.yml",
                "flour: {recipe: {station: mill, ingredients: [{item: \"minecraft:wheat\", amount: 8}], duration_ticks: 20}}\n");
        world.run(2000);
        assertTrue(mill.state().queue().isEmpty());
        assertEquals(4, Live.count(mill.state().outputs().toArray(ItemStack[]::new)).get(own("mc:wheat")));
    }

    /** Sale con lo que trajo quien la encargó, aunque se haya ido y el servidor se haya reiniciado. */
    @Test
    void theOrderKeepsWhatItsCookBrings() {
        List<com.sack.rpgroll.cooking.model.Quality> made = new java.util.ArrayList<>();
        world.items = new Kitchen.Items() {
            @Override
            public java.util.Optional<ItemStack> create(ItemRef ref, int amount) {
                return Live.create(ref, amount);
            }

            @Override
            public ItemStack graded(ItemStack item, com.sack.rpgroll.cooking.model.Quality quality) {
                made.add(quality);
                return item;
            }
        };
        world.restart();
        Station mill = world.place(StationKind.MILL);
        world.hand = new Hand(40, 1, 1.25);
        Player cook = world.player(Live.inventory(Live.stack(WHEAT, 4), null));
        world.service.enqueue(cook, mill, recipe("flour"), 2);
        world.hand = Hand.NONE;
        world.service.unload(world.chunk);
        world.restart();
        world.run(8000);
        String line = cook.getUniqueId().getLeastSignificantBits() + " flour 1.25";
        assertEquals(List.of(line, line), world.finished);
        assertEquals(List.of(com.sack.rpgroll.cooking.model.Quality.EXCELLENT, com.sack.rpgroll.cooking.model.Quality.EXCELLENT), made);
    }
}
