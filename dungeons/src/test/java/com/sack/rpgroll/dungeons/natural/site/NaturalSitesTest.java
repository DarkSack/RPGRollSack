package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.natural.GuardianSpec;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalLibrary;
import com.sack.rpgroll.dungeons.natural.NaturalService;
import com.sack.rpgroll.dungeons.natural.Naturals;

import net.kyori.adventure.key.Key;

import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.inventory.Inventory;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ruina de prueba: la Cripta en la caja (2,60,2)-(12,70,12), dentro del chunk 0,0, con suelo a y=63. */
class NaturalSitesTest {

    @TempDir
    Path folder;

    private final UUID worldId = UUID.randomUUID();
    private final World world = mock(World.class);
    private final Chunk chunk = mock(Chunk.class);
    private final Plugin plugin = mock(Plugin.class);
    private final Server server = mock(Server.class);
    private final NaturalService service = mock(NaturalService.class);
    private final NaturalLibrary naturals = mock(NaturalLibrary.class);
    private final LangManager lang = mock(LangManager.class);
    private final LootTable lootTable = mock(LootTable.class);
    private final AtomicLong clock = new AtomicLong(1_000);
    private final BoundingBox box = new BoundingBox(2, 60, 2, 12, 70, 12);
    private final SiteKey key = SiteKey.of(worldId, box);

    private final List<Player> online = new ArrayList<>();
    private final List<BlockState> tiles = new ArrayList<>();
    private final Map<Long, Block> containerBlocks = new HashMap<>();
    private final Map<UUID, LivingEntity> spawned = new LinkedHashMap<>();
    private final Map<LivingEntity, Double> guards = new HashMap<>();
    private org.mockito.MockedStatic<com.sack.rpgroll.dungeons.integration.MobsIntegration> mobs;
    private SiteStore store;
    private boolean spawnsAllowed = true;

    @BeforeEach
    void mobsPlugin() {
        mobs = org.mockito.Mockito.mockStatic(com.sack.rpgroll.dungeons.integration.MobsIntegration.class);
        mobs.when(() -> com.sack.rpgroll.dungeons.integration.MobsIntegration.guard(any(), any(),
                org.mockito.ArgumentMatchers.anyDouble())).thenAnswer(i -> guards.put(i.getArgument(0), i.getArgument(2)));
    }

    @org.junit.jupiter.api.AfterEach
    void closeMobs() {
        mobs.close();
    }

    NaturalSitesTest() {
        when(plugin.getName()).thenReturn("RPGRoll-Dungeons");
        when(plugin.namespace()).thenReturn("rpgroll-dungeons");
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("test"));
        when(server.getOnlinePlayers()).thenAnswer(i -> List.copyOf(online));
        when(server.getEntity(any())).thenAnswer(i -> spawned.get(i.<UUID>getArgument(0)));
        when(server.getLootTable(NamespacedKey.minecraft("chests/simple_dungeon"))).thenReturn(lootTable);
        when(server.getWorld(worldId)).thenReturn(world);

        when(service.live(any())).thenReturn(true);
        natural(Naturals.crypt());

        when(world.getUID()).thenReturn(worldId);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        Chunk empty = mock(Chunk.class);
        when(empty.getStructures()).thenReturn(List.of());
        when(empty.getTileEntities()).thenReturn(new BlockState[0]);
        when(world.getChunkAt(anyInt(), anyInt())).thenReturn(empty);
        when(world.getChunkAt(0, 0)).thenReturn(chunk);

        Block air = mock(Block.class);
        when(air.isPassable()).thenReturn(true);
        Block stone = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(i -> {
            int x = i.getArgument(0);
            int y = i.getArgument(1);
            int z = i.getArgument(2);
            Block container = containerBlocks.get(SiteRecord.pack(x, y, z));
            return container != null ? container : y >= 64 ? air : stone;
        });
        when(world.spawnEntity(any(Location.class), any(EntityType.class))).thenAnswer(i -> {
            LivingEntity entity = mock(LivingEntity.class);
            UUID id = UUID.randomUUID();
            when(entity.getUniqueId()).thenReturn(id);
            PersistentDataContainer data = mock(PersistentDataContainer.class);
            Map<Object, Object> saved = new HashMap<>();
            doAnswer(s -> saved.put(s.getArgument(0), s.getArgument(2))).when(data).set(any(), any(), any());
            when(data.has(any(NamespacedKey.class))).thenAnswer(h -> saved.containsKey(h.<Object>getArgument(0)));
            when(entity.getPersistentDataContainer()).thenReturn(data);
            when(entity.getWorld()).thenReturn(world);
            when(entity.isValid()).thenReturn(spawnsAllowed);
            spawned.put(id, entity);
            return entity;
        });

        // Minecraft infla 12 bloques la caja de una estructura con adaptación al terreno: la ruina es la de sus piezas.
        GeneratedStructure generated = mock(GeneratedStructure.class);
        when(generated.getBoundingBox()).thenReturn(box.clone().expand(12));
        StructurePiece piece = mock(StructurePiece.class);
        when(piece.getBoundingBox()).thenReturn(box);
        when(generated.getPieces()).thenReturn(List.of(piece));
        when(chunk.getX()).thenReturn(0);
        when(chunk.getZ()).thenReturn(0);
        when(chunk.getWorld()).thenReturn(world);
        when(chunk.getStructures()).thenReturn(List.of(generated));
        when(chunk.getTileEntities()).thenAnswer(i -> tiles.toArray(new BlockState[0]));
    }

    @BeforeEach
    void openStore() {
        store = new SiteStore(folder, Runnable::run, Logger.getLogger("test"));
    }

    private void natural(NaturalDefinition n) {
        when(naturals.get("forgotten_crypt")).thenReturn(Optional.of(n));
    }

    private NaturalSites sites() {
        return new NaturalSites(plugin, service, naturals, store, lang, clock::get, new Random(7),
                generated -> Key.key("rpgroll_dungeons", "forgotten_crypt"));
    }

    private Player player(GameMode mode, double x, double z) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getGameMode()).thenReturn(mode);
        when(player.getWorld()).thenReturn(world);
        moveTo(player, x, z);
        online.add(player);
        return player;
    }

    private void moveTo(Player player, double x, double z) {
        when(player.getLocation()).thenReturn(new Location(world, x, 64, z));
    }

    private Chest chest(int x, int y, int z) {
        Chest chest = mock(Chest.class);
        when(chest.getX()).thenReturn(x);
        when(chest.getY()).thenReturn(y);
        when(chest.getZ()).thenReturn(z);
        Inventory inventory = mock(Inventory.class);
        when(inventory.isEmpty()).thenReturn(true);
        when(chest.getInventory()).thenReturn(inventory);
        tiles.add(chest);
        Block block = block(x, y, z);
        when(block.getState()).thenReturn(chest);
        containerBlocks.put(SiteRecord.pack(x, y, z), block);
        return chest;
    }

    private Block block(int x, int y, int z) {
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(x);
        when(block.getY()).thenReturn(y);
        when(block.getZ()).thenReturn(z);
        return block;
    }

    @Test
    void creativePlayerDoesNotWake() {
        player(GameMode.CREATIVE, 6, 6);

        sites().tick();

        verify(world, never()).spawnEntity(any(Location.class), any(EntityType.class));
    }

    @Test
    void guardiansDefendTheirRuin() {
        player(GameMode.SURVIVAL, 6, 6);

        sites().tick();

        assertEquals(java.util.Set.copyOf(spawned.values()), guards.keySet());
        // 10 x 10 de punta a punta son 14,1, y 8 más.
        guards.values().forEach(radius -> assertEquals(22.1, radius, 0.1));
        assertEquals(16, NaturalSites.guardRadius(new BoundingBox(0, 0, 0, 2, 5, 2)));
        assertEquals(64, NaturalSites.guardRadius(new BoundingBox(0, 0, 0, 200, 5, 200)));
    }

    @Test
    void guardiansAreNotPersistentAndTagged() {
        Player ana = player(GameMode.SURVIVAL, 6, 6);
        Chest chest = chest(5, 64, 5);

        sites().tick();

        assertEquals(5, spawned.size());
        for (LivingEntity guardian : spawned.values()) {
            verify(guardian).setPersistent(false);
            verify(guardian).setRemoveWhenFarAway(false);
            verify(guardian.getPersistentDataContainer()).set(any(NamespacedKey.class), eq(PersistentDataType.STRING),
                    eq(key.asString()));
        }
        verify(chest).setLootTable(lootTable, Objects.hash(key, SiteRecord.pack(5, 64, 5)));
        verify(lang).send(ana, "natural.wake");
    }

    @Test
    void eachChestGetsItsOwnLoot() {
        player(GameMode.SURVIVAL, 6, 6);
        Chest one = chest(5, 64, 5);
        Chest two = chest(9, 64, 9);

        sites().tick();

        ArgumentCaptor<Long> first = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Long> second = ArgumentCaptor.forClass(Long.class);
        verify(one).setLootTable(eq(lootTable), first.capture());
        verify(two).setLootTable(eq(lootTable), second.capture());
        assertNotEquals(first.getValue(), second.getValue());
    }

    @Test
    void playerChestPlacedAfterScanIsNotTheRuins() {
        player(GameMode.SURVIVAL, 6, 6);
        chest(5, 64, 5);
        NaturalSites sites = sites();
        sites.tick();

        chest(7, 64, 7);
        sites.onChunkLoad(chunk);

        assertTrue(sites.isLockedContainer(block(5, 64, 5)));
        assertFalse(sites.isLockedContainer(block(7, 64, 7)));
    }

    /** Leer las estructuras de un chunk carga el chunk donde empiezan, y eso avisa de otros antes de terminar. */
    @Test
    void chunksThatLoadWhileReadingStructuresDoNotBreakTheScan() {
        NaturalSites sites = sites();
        SiteRecord record = store.getOrCreate(key, "forgotten_crypt");
        List<GeneratedStructure> structures = List.copyOf(chunk.getStructures());
        when(chunk.getStructures()).thenAnswer(i -> {
            for (int x = 1; x <= 3; x++) {
                Chunk neighbour = mock(Chunk.class);
                when(neighbour.getWorld()).thenReturn(world);
                when(neighbour.getX()).thenReturn(x);
                sites.onChunkLoad(neighbour);
            }
            return structures;
        });

        sites.onChunkLoad(chunk);

        assertTrue(record.scannedChunks().contains(Chunk.getChunkKey(0, 0)));
    }

    @Test
    void playerChestPlacedBeforeTheFirstWakeIsNotTheRuins() {
        chest(5, 64, 5);
        NaturalSites sites = sites();
        Chest placed = chest(7, 64, 7);
        sites.onContainerPlaced(block(7, 64, 7));

        player(GameMode.SURVIVAL, 6, 6);
        sites.tick();

        assertTrue(sites.isLockedContainer(block(5, 64, 5)));
        assertFalse(sites.isLockedContainer(block(7, 64, 7)));
        verify(placed, never()).setLootTable(any(), anyLong());
    }

    @Test
    void lastGuardianDeathClearsAndSaves() {
        Player ana = player(GameMode.SURVIVAL, 6, 6);
        chest(5, 64, 5);
        NaturalSites sites = sites();
        sites.tick();

        List<LivingEntity> guardians = List.copyOf(spawned.values());
        for (int i = 0; i < guardians.size() - 1; i++) {
            sites.onGuardianDeath(guardians.get(i));
        }
        assertTrue(sites.isLockedContainer(block(5, 64, 5)));
        sites.onGuardianDeath(guardians.getLast());
        sites.tick();

        assertFalse(sites.isLockedContainer(block(5, 64, 5)));
        verify(lang).send(ana, "natural.cleared");
        SiteRecord saved = new SiteStore(folder, Runnable::run, Logger.getLogger("test")).get(key).orElseThrow();
        assertTrue(saved.cleared());
        assertEquals(1_000, saved.clearedAt());
    }

    @Test
    void staysAwakeWhileOnePlayerRemains() {
        Player ana = player(GameMode.SURVIVAL, 6, 6);
        Player leo = player(GameMode.SURVIVAL, 8, 8);
        NaturalSites sites = sites();
        sites.tick();

        moveTo(leo, 500, 500);
        clock.addAndGet(61_000);
        sites.tick();
        spawned.values().forEach(guardian -> verify(guardian, never()).remove());

        moveTo(ana, 25, 6); // a 13 bloques: todavía cerca
        clock.addAndGet(61_000);
        sites.tick();
        spawned.values().forEach(guardian -> verify(guardian, never()).remove());

        moveTo(ana, 500, 500);
        clock.addAndGet(61_000);
        sites.tick();
        spawned.values().forEach(guardian -> verify(guardian).remove());
    }

    @Test
    void restartLeavesSiteDormantNotCleared() {
        player(GameMode.SURVIVAL, 6, 6);
        NaturalSites first = sites();
        first.tick();

        first.shutdown();

        spawned.values().forEach(guardian -> verify(guardian).remove());
        store = new SiteStore(folder, Runnable::run, Logger.getLogger("test"));
        SiteRecord record = store.get(key).orElseThrow();
        assertFalse(record.cleared());
        assertTrue(SiteLifecycle.canWake(record, Naturals.crypt(), true, clock.get()));

        spawned.clear();
        sites().tick();
        assertEquals(5, spawned.size());
    }

    @Test
    void disabledNaturalSleepsOnRefresh() {
        player(GameMode.SURVIVAL, 6, 6);
        NaturalSites sites = sites();
        sites.tick();

        when(service.live(any())).thenReturn(false);
        sites.refreshLive();

        spawned.values().forEach(guardian -> verify(guardian).remove());
    }

    @Test
    void noGuardiansMeansClearedOnFirstVisit() {
        natural(Naturals.withGuardians(Naturals.crypt(), List.of()));
        player(GameMode.SURVIVAL, 6, 6);
        Chest chest = chest(5, 64, 5);

        NaturalSites sites = sites();
        sites.tick();

        verify(world, never()).spawnEntity(any(Location.class), any(EntityType.class));
        verify(chest).setLootTable(eq(lootTable), anyLong());
        assertTrue(store.get(key).orElseThrow().cleared());
        assertFalse(sites.isLockedContainer(block(5, 64, 5)));
    }

    @Test
    void unloadingAGuardianPutsTheSiteToSleep() {
        player(GameMode.SURVIVAL, 6, 6);
        NaturalSites sites = sites();
        sites.tick();
        LivingEntity first = spawned.values().iterator().next();

        sites.onEntitiesUnload(List.<Entity>of(first));

        spawned.values().forEach(guardian -> verify(guardian, atLeastOnce()).remove());
        assertFalse(store.get(key).orElseThrow().cleared());
    }

    @Test
    void terrainMarginAroundTheRuinsIsNotTheRuins() {
        player(GameMode.SURVIVAL, 14, 14); // mismo chunk, dentro de la caja inflada, fuera de la ruina

        sites().tick();

        verify(world, never()).spawnEntity(any(Location.class), any(EntityType.class));
    }

    @Test
    void cancelledSpawnIsNotAGuardian() {
        spawnsAllowed = false; // otro plugin cancela la aparición
        Player ana = player(GameMode.SURVIVAL, 6, 6);
        chest(5, 64, 5);

        NaturalSites sites = sites();
        sites.tick();

        assertTrue(store.get(key).orElseThrow().cleared());
        assertFalse(sites.isLockedContainer(block(5, 64, 5)));
        verify(lang, never()).send(ana, "natural.wake");
    }

    @Test
    void vanishedGuardianDoesNotLockTheChestsForever() {
        Player ana = player(GameMode.SURVIVAL, 6, 6);
        chest(5, 64, 5);
        NaturalSites sites = sites();
        sites.tick();

        List<LivingEntity> guardians = List.copyOf(spawned.values());
        spawned.remove(guardians.getFirst().getUniqueId()); // desaparece sin morir (otro plugin, conversión...)
        for (int i = 1; i < guardians.size(); i++) {
            sites.onGuardianDeath(guardians.get(i));
        }
        sites.tick();

        assertFalse(sites.isLockedContainer(block(5, 64, 5)));
        assertTrue(store.get(key).orElseThrow().cleared());
        verify(lang).send(ana, "natural.cleared");
    }

    // ============ Guardianes que se perdían solos ============

    @Test
    void guardiansDoNotBurnInTheSunUnlessTheYamlSaysSo() {
        natural(Naturals.withGuardians(Naturals.crypt(), List.of(new GuardianSpec(null, "ZOMBIE", null, 1),
                new GuardianSpec(null, "HUSK", null, 1, true))));
        NaturalSites sites = awakeRuins();
        List<LivingEntity> guardians = List.copyOf(spawned.values());

        assertTrue(burnCancelled(sites, EntityCombustEvent.class, guardians.get(0)));
        assertFalse(burnCancelled(sites, EntityCombustEvent.class, guardians.get(1)));
        assertFalse(burnCancelled(sites, EntityCombustEvent.class, mock(LivingEntity.class)));
        assertFalse(burnCancelled(sites, EntityCombustByEntityEvent.class, guardians.get(0)), "una espada ígnea sí prende");
        assertFalse(burnCancelled(sites, EntityCombustByBlockEvent.class, guardians.get(0)), "la lava también");
    }

    private static boolean burnCancelled(NaturalSites sites, Class<? extends EntityCombustEvent> type, Entity entity) {
        EntityCombustEvent event = mock(type);
        when(event.getEntity()).thenReturn(entity);
        new NaturalSiteListener(sites).onCombust(event);
        return setCancelled(event);
    }

    @Test
    void aGuardianDoesNotTurnIntoAnotherCreature() {
        NaturalSites sites = awakeRuins();

        EntityTransformEvent guardian = transform(anyGuardian());
        new NaturalSiteListener(sites).onTransform(guardian);
        verify(guardian).setCancelled(true);

        EntityTransformEvent other = transform(mock(LivingEntity.class));
        new NaturalSiteListener(sites).onTransform(other);
        verify(other, never()).setCancelled(true);
    }

    @Test
    void guardiansDoNotHurtEachOther() {
        NaturalSites sites = awakeRuins();
        List<LivingEntity> guardians = List.copyOf(spawned.values());
        Projectile arrow = mock(Projectile.class);
        when(arrow.getShooter()).thenReturn(guardians.get(0));

        assertTrue(cancelled(sites, arrow, guardians.get(1)));
        assertTrue(cancelled(sites, guardians.get(0), guardians.get(1)));
        assertFalse(cancelled(sites, online.get(0), guardians.get(1)));
        assertFalse(cancelled(sites, arrow, online.get(0)));
    }

    private NaturalSites awakeRuins() {
        player(GameMode.SURVIVAL, 6, 6);
        NaturalSites sites = sites();
        sites.tick();
        return sites;
    }

    private LivingEntity anyGuardian() {
        return spawned.values().iterator().next();
    }

    private static EntityTransformEvent transform(Entity entity) {
        EntityTransformEvent event = mock(EntityTransformEvent.class);
        when(event.getEntity()).thenReturn(entity);
        return event;
    }

    private static boolean cancelled(NaturalSites sites, Entity damager, Entity victim) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getEntity()).thenReturn(victim);
        new NaturalSiteListener(sites).onDamage(event);
        return setCancelled(event);
    }

    private static boolean setCancelled(Object event) {
        return mockingDetails(event).getInvocations().stream()
                .anyMatch(i -> i.getMethod().getName().equals("setCancelled"));
    }
}
