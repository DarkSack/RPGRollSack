package com.sack.rpgroll.traders.stall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.fakes.FakeChunks;
import com.sack.rpgroll.traders.fakes.FakeShops;
import com.sack.rpgroll.traders.fakes.FakeSpawnWorld;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Spawns;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import com.sack.rpgroll.traders.stock.StockService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Logger;

/** Los puestos de jugador, con un mundo de bloques y unas tiendas en memoria. */
class StallServiceTest {

    static final UUID ANA = new UUID(0, 1);
    static final UUID BETO = new UUID(0, 2);

    final List<TraderDef> defs = new ArrayList<>(List.of(Spawns.trader("player_stand", "type: PLAYER_RUN")));
    final TraderRegistry registry = new TraderRegistry(() -> defs, List::of, List::of, Logger.getAnonymousLogger());
    final MemoryTradeStore store = new MemoryTradeStore();
    final MutableClock clock = new MutableClock();
    final FakeSpawnWorld world = new FakeSpawnWorld();
    final FakeChunks chunks = new FakeChunks();
    final PlacedBlocks placed = new PlacedBlocks();
    final FakeShops shops = new FakeShops();
    final Player ana = player(ANA);
    StallSettings settings = new StallSettings("player_stand", ItemRef.parse("traders:licencia"), 2, 3456, Duration.ofSeconds(5));
    boolean licensed = true;
    TraderSpawnService spawns;
    StallService stalls;

    StallServiceTest() {
        registry.reload();
        start();
    }

    /** Como al arrancar el servidor: los servicios nuevos sobre la misma base y el mismo mundo. */
    void start() {
        world.entities.clear();
        world.names.clear();
        spawns = new TraderSpawnService(registry, store, new StockService(store, clock, Duration.ofSeconds(15), ZoneOffset.UTC),
                world, Spawns.settings(""), clock, new Random(1), Logger.getAnonymousLogger());
        stalls = new StallService(() -> settings, () -> shops, store, registry, spawns, placed,
                (player, item) -> licensed, name -> name.equals("world") ? chunks.world : null);
        spawns.load();
        stalls.load();
        stalls.tick();
    }

    static Player player(UUID id) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(id);
        return p;
    }

    /** Un barril marcado como puesto, con suelo y sitio detrás, que puso Ana mirando al sur. */
    Block post(int x) {
        Block b = chunks.block(x, 64, 0, Material.BARREL);
        chunks.block(x, 63, 1, Material.STONE);
        placed.put(b, "puesto_comercial");
        return b;
    }

    Stall put(int x) {
        return stalls.place(ana, post(x), 0);
    }

    TraderInstance trader() {
        return spawns.nearest(new Location(chunks.world, 0, 64, 0), 50).orElseThrow();
    }

    List<String> names() {
        return List.copyOf(world.names.values());
    }

    @Test
    void saysWhyItCannotBePlaced() {
        assertEquals(Optional.empty(), stalls.refuse(ana));
        licensed = false;
        assertEquals(Optional.of("stall.no_license"), stalls.refuse(ana));
        settings = new StallSettings("player_stand", null, 2, 3456, Duration.ofSeconds(5)); // license: "" = no hace falta
        assertEquals(Optional.empty(), stalls.refuse(ana));
        put(0);
        put(3);
        assertEquals(Optional.of("stall.too_many"), stalls.refuse(ana));
        assertEquals(Optional.empty(), stalls.refuse(player(BETO)));
        shops.ready = false;
        assertEquals(Optional.of("stall.unavailable"), stalls.refuse(player(BETO)));
        shops.ready = true;
        defs.clear();
        registry.reload();
        assertEquals(Optional.of("stall.unavailable"), stalls.refuse(player(BETO)), "sin el archivo del comerciante");
    }

    @Test
    void nobodyComesUntilAShopIsChosen() {
        Block b = post(0);
        Stall s = stalls.place(ana, b, 0);
        stalls.tick();
        assertTrue(world.entities.isEmpty());
        assertEquals(Optional.of(s), stalls.at(b));
        assertTrue(stalls.choose(s, shops.add(ANA, "Panes de Ana")));
        assertEquals(List.of("Panes de Ana"), names());
        assertEquals(ANA, stalls.ofInstance(trader().id()).orElseThrow().owner());
    }

    @Test
    void someoneElsesShopCannotBeChosen() {
        Stall s = put(0);
        assertFalse(stalls.choose(s, shops.add(BETO, "De Beto")));
        assertFalse(stalls.choose(s, UUID.randomUUID()));
        assertTrue(world.entities.isEmpty());
    }

    @Test
    void anotherShopOrAnotherNameRedoesTheTrader() {
        Block b = post(0);
        Stall s = stalls.place(ana, b, 0);
        UUID bread = shops.add(ANA, "Panes");
        stalls.choose(s, bread);
        stalls.choose(stalls.at(b).orElseThrow(), shops.add(ANA, "Herramientas"));
        assertEquals(List.of("Herramientas"), names());
        stalls.choose(stalls.at(b).orElseThrow(), bread);
        shops.rename(bread, "Panes y tartas");
        stalls.tick();
        assertEquals(List.of("Panes y tartas"), names());
    }

    /** El nombre es del puesto, no del archivo: también al volver a cargarse el chunk. */
    @Test
    void theBodyKeepsTheNameWhenItComesBack() {
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        world.entities.clear();
        world.names.clear();
        spawns.tick();
        assertEquals(List.of("Panes"), names());
    }

    @Test
    void removingTheStallLeavesTheShopAlone() {
        Block b = post(0);
        UUID shop = shops.add(ANA, "Panes");
        Stall s = stalls.place(ana, b, 0);
        stalls.choose(s, shop);
        stalls.remove(stalls.at(b).orElseThrow());
        assertTrue(world.entities.isEmpty());
        assertEquals(Optional.empty(), stalls.at(b));
        assertTrue(store.allStalls().isEmpty());
        assertTrue(shops.shops.containsKey(shop));
        start();
        assertTrue(world.entities.isEmpty());
    }

    @Test
    void aDeletedShopLeavesTheStallToBeSetUpAgain() {
        Block b = post(0);
        UUID shop = shops.add(ANA, "Panes");
        stalls.choose(stalls.place(ana, b, 0), shop);
        shops.shops.remove(shop);
        stalls.tick();
        assertTrue(world.entities.isEmpty());
        assertNull(stalls.at(b).orElseThrow().shop());
        assertNull(store.allStalls().getFirst().shop());
    }

    /** Un arranque sin Economy no puede borrar lo que eligió cada dueño. */
    @Test
    void withoutEconomyTheTraderLeavesAndTheChoiceStays() {
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        shops.ready = false;
        stalls.tick();
        assertTrue(world.entities.isEmpty());
        start();
        assertTrue(world.entities.isEmpty());
        shops.ready = true;
        stalls.tick();
        assertEquals(List.of("Panes"), names());
    }

    /** WorldEdit no avisa: el bloque deja de estar y ya. */
    @Test
    void aVanishedBlockTakesTheStallWithIt() {
        Block b = post(0);
        stalls.choose(stalls.place(ana, b, 0), shops.add(ANA, "Panes"));
        when(b.getType()).thenReturn(Material.AIR);
        chunks.unloaded.add("0,0");
        stalls.tick();
        assertEquals(1, store.allStalls().size(), "con el chunk sin cargar no se sabe");
        chunks.unloaded.clear();
        stalls.tick();
        assertTrue(store.allStalls().isEmpty());
        assertTrue(world.entities.isEmpty());
    }

    @Test
    void everythingIsStillThereAfterARestart() {
        Block b = post(0);
        UUID shop = shops.add(ANA, "Panes");
        stalls.choose(stalls.place(ana, b, 90), shop);
        Stall before = stalls.at(b).orElseThrow();
        start();
        assertEquals(before, stalls.at(b).orElseThrow());
        assertEquals(1, world.entities.size());
        // El comerciante sale del puesto: guardado aparte, un corte entre las dos escrituras lo dejaría suelto.
        assertTrue(store.allInstances().isEmpty());
    }

    /** En un mundo descargado no se toca nada, y el de un chunk sin cargar no carga el chunk. */
    @Test
    void whatIsNotLoadedWaits() {
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        chunks.unloaded.add("0,0");
        start();
        assertTrue(world.entities.isEmpty());
        chunks.unloaded.clear();
        stalls.tick();
        assertEquals(1, world.entities.size());
        store.saveStall(new Stall(UUID.randomUUID(), ANA, null, "borrado", 0, 64, 0, 0));
        start();
        assertEquals(2, store.allStalls().size());
    }

    /** /rpgtraders remove quita al más cercano; el del puesto vuelve, porque el puesto sigue ahí. */
    @Test
    void theTraderComesBackWhileItsStallStands() {
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        spawns.despawn(trader().id());
        assertTrue(world.entities.isEmpty());
        stalls.tick();
        assertEquals(1, world.entities.size());
    }

    /** Un menú abierto puede tener el puesto de antes. */
    @Test
    void nowIsTheStallAsItIs() {
        Stall before = put(0);
        UUID shop = shops.add(ANA, "Panes");
        stalls.choose(before, shop);
        assertEquals(shop, stalls.now(before).orElseThrow().shop());
        stalls.remove(before);
        put(0); // otro en el mismo sitio
        assertEquals(Optional.empty(), stalls.now(before));
    }

    @Test
    void pickingItUpGivesOneItemAndClearsTheBlock() {
        Block b = post(0);
        Stall s = stalls.place(ana, b, 0);
        stalls.choose(s, shops.add(ANA, "Panes"));
        assertEquals(Optional.of("puesto_comercial"), stalls.pickUp(s));
        verify(b).setType(Material.AIR);
        assertTrue(world.entities.isEmpty());
        assertEquals(Optional.empty(), placed.at(b));
        assertEquals(Optional.empty(), stalls.pickUp(s), "ya no está: no da otro");
        verify(b).setType(Material.AIR);
    }

    Block chest(int x, int z) {
        return chunks.block(x, 64, z, Material.BARREL);
    }

    @Test
    void aChestGoesNextToAStallOfYours() {
        Block post = post(0);
        stalls.place(ana, post, 0);
        Block east = chest(1, 0);
        assertEquals(Optional.of("stall.chest_where"), stalls.refuseChest(ana, chest(9, 9)));
        assertEquals(Optional.of("stall.chest_where"), stalls.refuseChest(player(BETO), east));
        assertEquals(Optional.empty(), stalls.refuseChest(ana, east));
        stalls.placeChest(ana, east);
        assertEquals(Optional.of("stall.chest_taken"), stalls.refuseChest(ana, chest(-1, 0)));
        assertEquals(stalls.at(post), stalls.ofChest(east));
        assertEquals(Optional.empty(), stalls.ofChest(chest(-1, 0)));
        start();
        assertEquals(stalls.at(post), stalls.ofChest(east));
        stalls.choose(stalls.at(post).orElseThrow(), shops.add(ANA, "Panes"));
        assertEquals(stalls.at(post), stalls.ofChest(east), "elegir tienda no lo suelta");
        stalls.removeChest(stalls.at(post).orElseThrow());
        assertEquals(Optional.empty(), stalls.ofChest(east));
        assertEquals(Optional.empty(), stalls.refuseChest(ana, chest(-1, 0)));
    }

    /** Si no, bastaría con poner el puesto propio al lado para vaciar el cofre de otro en la tienda propia. */
    @Test
    void aStallOfSomeoneElseNextToTheChestDoesNotTakeIt() {
        stalls.place(ana, post(0), 0);
        Block chest = chest(1, 0);
        stalls.placeChest(ana, chest);
        Stall other = stalls.place(player(BETO), post(2), 0);
        assertEquals(ANA, stalls.ofChest(chest).orElseThrow().owner());
        assertNull(stalls.now(other).orElseThrow().chest());
    }

    @Test
    void betweenTwoStallsItIsForTheOneWithout() {
        Block a = post(0);
        Block b = post(2);
        stalls.place(ana, a, 0);
        stalls.placeChest(ana, chest(-1, 0));
        stalls.place(ana, b, 0);
        assertEquals(Optional.empty(), stalls.refuseChest(ana, chest(1, 0)));
        stalls.placeChest(ana, chest(1, 0));
        assertEquals(stalls.at(b), stalls.ofChest(chest(1, 0)));
    }

    @Test
    void aStallIsNotPickedUpWithItsChestOn() {
        Block b = post(0);
        stalls.place(ana, b, 0);
        stalls.placeChest(ana, chest(1, 0));
        Stall s = stalls.at(b).orElseThrow();
        assertEquals(Optional.empty(), stalls.pickUp(s));
        assertEquals(Optional.of(s), stalls.at(b));
        stalls.removeChest(s);
        assertEquals(Optional.of("puesto_comercial"), stalls.pickUp(stalls.at(b).orElseThrow()));
    }

    @Test
    void itStandsBehindTheStallFacingWhoPlacedIt() {
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        TraderInstance i = trader();
        assertEquals(List.of(0.5, 64.0, 1.5), List.of(i.x(), i.y(), i.z()));
        assertEquals(180, i.yaw());
    }

    @Test
    void withoutRoomBehindItStandsOnTop() {
        Block b = chunks.block(0, 64, 0, Material.BARREL); // sin suelo detrás
        placed.put(b, "puesto_comercial");
        stalls.choose(stalls.place(ana, b, 0), shops.add(ANA, "Panes"));
        assertEquals(List.of(0.5, 65.0, 0.5), List.of(trader().x(), trader().y(), trader().z()));
        Block walled = post(5);
        chunks.block(5, 65, 1, Material.STONE); // un solo bloque libre
        stalls.choose(stalls.place(ana, walled, 0), shops.add(ANA, "Tartas"));
        assertTrue(spawns.nearest(new Location(chunks.world, 5.5, 65, 0.5), 0.1).isPresent());
    }

    @Test
    void whereNobodyIsLetInTheKeeperIsTriedOnceAMinute() {
        world.cancel = true;
        stalls.choose(put(0), shops.add(ANA, "Panes"));
        for (int i = 0; i < 59; i++) {
            stalls.tick();
            clock.advance(Duration.ofSeconds(1));
        }
        assertEquals(1, world.tries);
        world.cancel = false;
        clock.advance(Duration.ofSeconds(1));
        stalls.tick();
        assertEquals(List.of("Panes"), names());
    }
}
