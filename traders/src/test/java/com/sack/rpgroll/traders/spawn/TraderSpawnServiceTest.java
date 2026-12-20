package com.sack.rpgroll.traders.spawn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.FakeSpawnWorld;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Spawns;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.SpawnWorld.Near;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.UsageRow;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Logger;

class TraderSpawnServiceTest {

    static final String ALWAYS = "chance: 1\nplayer-cooldown: 10m\ndefault-lifetime: 20m\n"
            + "limits: {global: 5, per-world: 5, radius: 1000, in-radius: 2}\n";

    final List<TraderDef> defs = new ArrayList<>(List.of(Spawns.trader("goblin", "type: WANDERING, lifetime: 5m")));
    final TraderRegistry registry = new TraderRegistry(() -> defs, List::of, List::of, Logger.getAnonymousLogger());
    final MemoryTradeStore store = new MemoryTradeStore();
    final StockService stock = new StockService(store, new MutableClock(), Duration.ofSeconds(15), ZoneOffset.UTC);
    final FakeSpawnWorld world = new FakeSpawnWorld();
    final MutableClock clock = new MutableClock();
    final World overworld = mock(World.class);
    final Location here = new Location(overworld, 10.5, 64, 10.5, 90, 0);
    TraderSpawnService service;
    boolean camp;

    @BeforeEach
    void setUp() {
        when(overworld.getName()).thenReturn("world");
        registry.reload();
        world.context = SpawnRulesTest.HERE;
        service = service(Spawns.settings(ALWAYS));
    }

    TraderSpawnService service(SpawnSettings settings) {
        return new TraderSpawnService(registry, store, stock, world, settings, clock, new Random(1),
                Logger.getAnonymousLogger());
    }

    TraderDef goblin() {
        return registry.trader("goblin").orElseThrow();
    }

    Near player() {
        return new Near(UUID.randomUUID(), "world", 0, 64, 0, () -> world.context, new SpotFinderTest.Flat(), r -> camp);
    }

    @Test
    void permanentIsSavedAndComesBackAfterRestart() {
        TraderInstance i = service.place(goblin(), here).orElseThrow();
        assertEquals(List.of(i), store.allInstances());
        service.shutdown();
        assertTrue(world.entities.isEmpty());
        service = service(Spawns.settings(ALWAYS));
        service.load();
        assertEquals(1, world.entities.size());
        assertEquals(Optional.of(goblin()), service.traderOf(i.id()));
        assertTrue(service.permanent(i.id()));
    }

    @Test
    void temporaryIsNeverSaved() {
        TraderInstance i = service.summon(goblin(), here).orElseThrow();
        assertTrue(store.allInstances().isEmpty());
        assertFalse(service.permanent(i.id()));
        assertEquals(clock.millis() + Duration.ofMinutes(5).toMillis(), i.expiresAt());
        assertEquals(List.of("+goblin"), world.announced);
    }

    @Test
    void theStockOfOneThatLeavesIsForgotten() {
        TraderInstance stays = service.place(goblin(), here).orElseThrow();
        TraderInstance leaves = service.summon(goblin(), here).orElseThrow();
        UUID fromLastRun = UUID.randomUUID();
        for (UUID id : List.of(stays.id(), leaves.id(), fromLastRun)) {
            store.saveUsage(new UsageRow("trader:goblin:" + id, "x", 1, 0));
        }
        stock.load();
        clock.advance(Duration.ofMinutes(5));
        service.tick();
        assertEquals(2, store.allUsage().size());
        service.shutdown();
        service = service(Spawns.settings(ALWAYS));
        service.load();
        assertEquals(List.of("trader:goblin:" + stays.id()),
                store.allUsage().stream().map(UsageRow::scopeKey).toList());
    }

    @Test
    void oneBodyHoweverManyTicks() {
        service.place(goblin(), here);
        service.tick();
        service.tick();
        assertEquals(1, world.entities.size());
    }

    @Test
    void lostBodyComesBackOnlyWithItsChunk() {
        service.place(goblin(), here);
        world.entities.clear();
        world.loaded = false;
        service.tick();
        assertTrue(world.entities.isEmpty());
        world.loaded = true;
        service.tick();
        assertEquals(1, world.entities.size());
    }

    @Test
    void expiredInAnUnloadedChunkIsGone() {
        service.summon(goblin(), here);
        clock.advance(Duration.ofMinutes(4));
        service.tick();
        assertEquals(1, world.entities.size());
        clock.advance(Duration.ofMinutes(1));
        world.loaded = false;
        service.tick();
        assertTrue(world.entities.isEmpty());
        assertTrue(service.nearest(here, 5).isEmpty());
        assertEquals(List.of("+goblin", "-goblin"), world.announced);
    }

    @Test
    void naturalSpawnRespectsCooldownAndLimits() {
        world.players.add(player());
        service.naturalPass();
        assertEquals(1, world.entities.size());
        service.naturalPass();
        assertEquals(1, world.entities.size(), "enfriamiento del jugador");
        world.players.add(player());
        world.players.add(player());
        service.naturalPass();
        assertEquals(2, world.entities.size(), "límite por zona");
    }

    @Test
    void naturalSpawnRespectsChanceAndTheSwitch() {
        world.players.add(player());
        service(Spawns.settings("chance: 0")).naturalPass();
        service(Spawns.settings("enabled: false\nchance: 1")).naturalPass();
        assertTrue(world.entities.isEmpty());
    }

    @Test
    void cancelledBodyLeavesNothing() {
        world.players.add(player());
        world.cancel = true;
        assertTrue(service.place(goblin(), here).isEmpty());
        service.naturalPass();
        assertTrue(store.allInstances().isEmpty());
        assertTrue(world.announced.isEmpty());
        world.cancel = false;
        service.tick();
        assertTrue(world.entities.isEmpty());
        service.naturalPass();
        assertEquals(1, world.entities.size(), "el jugador no quedó en enfriamiento");
    }

    @Test
    void reloadChangesTheBodyAndUnknownTraderKeepsItsRow() {
        service.place(goblin(), here);
        defs.clear();
        registry.reload();
        service.reload(Spawns.settings(ALWAYS));
        assertTrue(world.entities.isEmpty());
        assertEquals(1, store.allInstances().size());
        defs.add(Spawns.trader("goblin", "type: WANDERING}\nbody: wandering\nx: {"));
        registry.reload();
        service.reload(Spawns.settings(ALWAYS));
        assertEquals(List.of("wandering"), List.copyOf(world.entities.values()));
    }

    @Test
    void missingWorldIsSkipped() {
        store.saveInstance(new TraderInstance(UUID.randomUUID(), "goblin", "borrado", 0, 64, 0, 0, 1, 0));
        service.load();
        assertTrue(world.entities.isEmpty());
        assertEquals(1, store.allInstances().size());
    }

    /** ¿Aparece alguien si el sorteo de la probabilidad saca {@code roll}? */
    boolean comes(String yaml, double roll) {
        world.entities.clear();
        world.players.clear();
        world.players.add(player());
        TraderSpawnService service = new TraderSpawnService(registry, store, stock, world, Spawns.settings(yaml), clock,
                new Random(1) {
                    @Override
                    public double nextDouble() {
                        return roll;
                    }
                }, Logger.getAnonymousLogger());
        service.naturalPass();
        return !world.entities.isEmpty();
    }

    @Test
    void aCampBringsThemMoreOften() {
        String yaml = "chance: 0.10\ncamp: { radius: 48, chance-multiplier: 2.0 }\n";
        assertTrue(comes(yaml, 0.05));
        assertFalse(comes(yaml, 0.15));
        camp = true;
        assertTrue(comes(yaml, 0.15));
        assertFalse(comes(yaml, 0.25));
        assertFalse(comes(yaml + "limits: { global: 0 }\n", 0.15));
        assertFalse(comes("chance: 0\n", 0.0));
    }

    /** El mapa: solo los de paso, de esas rarezas y de ese mundo. */
    @Test
    void nearestOfARarity() {
        TraderDef rare = Spawns.trader("raro", "type: WANDERING, rarity: rare, lifetime: 5m");
        defs.add(rare);
        registry.reload();
        service.place(rare, here.clone().add(1, 0, 0));
        service.summon(goblin(), here.clone().add(2, 0, 0));
        assertTrue(service.nearest(here, java.util.Set.of("rare")).isEmpty());
        service.summon(rare, here.clone().add(50, 0, 0));
        TraderInstance close = service.summon(rare, here.clone().add(20, 0, 0)).orElseThrow();
        assertEquals(close, service.nearest(here, java.util.Set.of("rare")).orElseThrow());
        World nether = mock(World.class);
        when(nether.getName()).thenReturn("nether");
        assertTrue(service.nearest(new Location(nether, 10, 64, 10), java.util.Set.of("rare")).isEmpty());
        assertTrue(service.nearest(here, java.util.Set.of("epic")).isEmpty());
    }

    @Test
    void despawnNearest() {
        service.place(goblin(), here);
        TraderInstance close = service.place(goblin(), here.clone().add(3, 0, 0)).orElseThrow();
        Location admin = here.clone().add(4, 0, 0);
        assertEquals(close, service.nearest(admin, 5).orElseThrow());
        assertTrue(service.despawn(close.id()));
        assertFalse(service.despawn(close.id()));
        assertEquals(1, store.allInstances().size());
        assertEquals(1, world.entities.size());
        assertTrue(service.nearest(here.clone().add(50, 0, 0), 5).isEmpty());
    }
}
