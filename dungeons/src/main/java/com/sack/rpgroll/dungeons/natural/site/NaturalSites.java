package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.engine.SpawnSpots;
import com.sack.rpgroll.dungeons.integration.MobsIntegration;
import com.sack.rpgroll.dungeons.natural.GuardianSpec;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalLibrary;
import com.sack.rpgroll.dungeons.natural.NaturalService;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackContent;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import net.kyori.adventure.key.Key;

import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.Lootable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.random.RandomGenerator;

/**
 * Las ruinas naturales en juego: las encuentra junto a los jugadores, las despierta con sus guardianes, rellena sus
 * contenedores y las da por despejadas. Solo desde el hilo principal.
 */
public final class NaturalSites {

    /** Clave del PDC de un guardián: la {@link SiteKey} de su ruina en texto. */
    public static final String GUARDIAN_KEY = "natural_site";

    /** Una ruina encontrada en un chunk. */
    private record Site(SiteKey key, BoundingBox box, String naturalId) {
    }

    private record ChunkRef(UUID world, long chunkKey) {
    }

    /** Una ruina despierta: guardianes vivos y la última vez que hubo alguien cerca. */
    private static final class Awake {
        final Site site;
        final Set<UUID> guardians = new HashSet<>();
        long lastSeen;

        Awake(Site site, long now) {
            this.site = site;
            this.lastSeen = now;
        }
    }

    private final Plugin plugin;
    private final NaturalService service;
    private final NaturalLibrary naturals;
    private final SiteStore store;
    private final LangManager lang;
    private final LongSupplier clock;
    private final RandomGenerator random;
    private final NamespacedKey guardianKey;
    private final NamespacedKey burnsKey;
    private final Function<GeneratedStructure, Key> structureKey;

    private final Map<ChunkRef, List<Site>> chunkCache = new HashMap<>();
    private final Map<SiteKey, Awake> awake = new LinkedHashMap<>();
    private final Map<UUID, SiteKey> owners = new HashMap<>();

    public NaturalSites(Plugin plugin, NaturalService service, NaturalLibrary naturals, SiteStore store,
            LangManager lang, LongSupplier clock, RandomGenerator random) {
        this(plugin, service, naturals, store, lang, clock, random, generated -> RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.STRUCTURE).getKey(generated.getStructure()));
    }

    /** {@code structureKey} se inyecta en las pruebas: {@code Structure} no se puede simular sin servidor. */
    NaturalSites(Plugin plugin, NaturalService service, NaturalLibrary naturals, SiteStore store, LangManager lang,
            LongSupplier clock, RandomGenerator random, Function<GeneratedStructure, Key> structureKey) {
        this.structureKey = structureKey;
        this.plugin = plugin;
        this.service = service;
        this.naturals = naturals;
        this.store = store;
        this.lang = lang;
        this.clock = clock;
        this.random = random;
        this.guardianKey = new NamespacedKey(plugin, GUARDIAN_KEY);
        this.burnsKey = new NamespacedKey(plugin, "burns_in_day");
    }

    /** Cada 20 ticks. */
    public void tick() {
        long now = clock.getAsLong();
        List<Player> players = plugin.getServer().getOnlinePlayers().stream()
                .filter(NaturalSites::counts).map(p -> (Player) p).toList();

        for (Player player : players) {
            Location at = player.getLocation();
            World world = at.getWorld();
            if (world == null) {
                continue;
            }
            for (Site site : sitesIn(world, at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                if (!awake.containsKey(site.key()) && site.box().contains(at.toVector())) {
                    tryWake(world, site, now);
                }
            }
        }

        for (Awake state : List.copyOf(awake.values())) {
            // Un guardián que desapareció sin morir (otro plugin, una conversión) no puede cerrar la ruina para siempre.
            state.guardians.removeIf(id -> {
                Entity entity = plugin.getServer().getEntity(id);
                boolean gone = entity == null || !entity.isValid();
                if (gone) {
                    owners.remove(id);
                }
                return gone;
            });
            if (state.guardians.isEmpty()) {
                clear(state);
                continue;
            }
            BoundingBox near = state.site.box().clone().expand(SiteLifecycle.NEARBY_MARGIN);
            boolean someone = players.stream().anyMatch(p -> p.getWorld().getUID().equals(state.site.key().world())
                    && near.contains(p.getLocation().toVector()));
            if (someone) {
                state.lastSeen = now;
            } else if (SiteLifecycle.shouldSleep(state.lastSeen, now)) {
                sleep(state);
            }
        }

        store.saveDirty();
    }

    public void onChunkLoad(Chunk chunk) {
        long chunkKey = Chunk.getChunkKey(chunk.getX(), chunk.getZ());
        for (Site site : sitesIn(chunk.getWorld(), chunk.getX(), chunk.getZ())) {
            Optional<SiteRecord> record = store.get(site.key());
            if (record.isEmpty() || record.get().scannedChunks().contains(chunkKey)) {
                continue;
            }
            scan(record.get(), site, chunk);
            store.markDirty(site.key());
            if (awake.containsKey(site.key())) {
                naturals.get(site.naturalId()).ifPresent(n -> fillLoot(chunk.getWorld(), site, record.get(), n));
            }
        }
    }

    /**
     * Un contenedor que pone un jugador no es de la ruina, aunque la ruina no se haya escaneado aún: sin esto, el
     * primer despertar lo tomaría por suyo y le daría botín en cada reaparición.
     */
    public void onContainerPlaced(Block block) {
        World world = block.getWorld();
        int cx = block.getX() >> 4;
        int cz = block.getZ() >> 4;
        for (Site site : sitesIn(world, cx, cz)) {
            if (!site.box().contains(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5)) {
                continue;
            }
            SiteRecord record = store.getOrCreate(site.key(), site.naturalId());
            if (!record.scannedChunks().contains(Chunk.getChunkKey(cx, cz))) {
                scan(record, site, world.getChunkAt(cx, cz));
            }
            record.containers().remove(SiteRecord.pack(block.getX(), block.getY(), block.getZ()));
            store.markDirty(site.key());
        }
    }

    public void onChunkUnload(Chunk chunk) {
        chunkCache.remove(new ChunkRef(chunk.getWorld().getUID(), Chunk.getChunkKey(chunk.getX(), chunk.getZ())));
    }

    /** Un guardián de una ruina despierta. */
    boolean isGuardian(Entity entity) {
        return owners.containsKey(entity.getUniqueId());
    }

    /** Si no, subían por la escalera y el sol despejaba la ruina por el jugador. */
    boolean isSunproof(Entity entity) {
        return isGuardian(entity) && !entity.getPersistentDataContainer().has(burnsKey);
    }

    public void onGuardianDeath(LivingEntity entity) {
        SiteKey key = owners.remove(entity.getUniqueId());
        Awake state = key == null ? null : awake.get(key);
        if (state == null) {
            return;
        }
        state.guardians.remove(entity.getUniqueId());
        if (state.guardians.isEmpty()) {
            clear(state);
        }
    }

    private void clear(Awake state) {
        SiteKey key = state.site.key();
        awake.remove(key);
        SiteRecord record = store.getOrCreate(key, state.site.naturalId());
        record.markCleared(clock.getAsLong());
        store.markDirty(key);
        World world = plugin.getServer().getWorld(key.world());
        if (world != null) {
            playersInside(world, state.site.box()).forEach(p -> lang.send(p, "natural.cleared"));
        }
    }

    /** Un guardián que se descarga duerme su ruina; uno suelto de antes de un reinicio se retira. */
    public void onEntitiesUnload(List<Entity> entities) {
        for (Entity entity : entities) {
            SiteKey key = owners.get(entity.getUniqueId());
            Awake state = key == null ? null : awake.get(key);
            if (state != null) {
                sleep(state);
            } else if (entity.getPersistentDataContainer().has(guardianKey, PersistentDataType.STRING)) {
                entity.remove();
            }
        }
    }

    /** Un contenedor de una ruina despierta: no se abre, no se rompe, no se vacía. */
    public boolean isLockedContainer(Block block) {
        long packed = SiteRecord.pack(block.getX(), block.getY(), block.getZ());
        UUID world = block.getWorld().getUID();
        for (Awake state : awake.values()) {
            if (!state.site.key().world().equals(world)
                    || !state.site.box().contains(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5)) {
                continue;
            }
            Optional<SiteRecord> record = store.get(state.site.key());
            if (record.isPresent() && record.get().containers().contains(packed)) {
                return true;
            }
        }
        return false;
    }

    /** Tras un reload: duerme las ruinas de naturales que ya no están vivas y olvida la caché de chunks. */
    public void refreshLive() {
        chunkCache.clear();
        for (Awake state : List.copyOf(awake.values())) {
            Optional<NaturalDefinition> n = naturals.get(state.site.naturalId());
            if (n.isEmpty() || !service.live(n.get())) {
                sleep(state);
            }
        }
    }

    /** En {@code onDisable}: retira los guardianes y guarda. */
    public void shutdown() {
        List.copyOf(awake.values()).forEach(this::sleep);
        store.flush();
    }

    private static boolean counts(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
    }

    /** Las ruinas que pasan por ese chunk, cacheadas hasta que se descargue. */
    private List<Site> sitesIn(World world, int cx, int cz) {
        ChunkRef ref = new ChunkRef(world.getUID(), Chunk.getChunkKey(cx, cz));
        List<Site> cached = chunkCache.get(ref);
        if (cached != null) {
            return cached;
        }
        // Sin computeIfAbsent: getStructures puede cargar otros chunks, y su aviso vuelve a entrar aquí.
        List<Site> found = new ArrayList<>();
        for (GeneratedStructure generated : world.getChunkAt(cx, cz).getStructures()) {
            Key key = structureKey.apply(generated);
            if (DatapackContent.NAMESPACE.equals(key.namespace()) && naturals.get(key.value()).isPresent()) {
                BoundingBox box = piecesBox(generated);
                found.add(new Site(SiteKey.of(ref.world(), box), box, key.value()));
            }
        }
        chunkCache.put(ref, found);
        return found;
    }

    private void tryWake(World world, Site site, long now) {
        NaturalDefinition n = naturals.get(site.naturalId()).orElse(null);
        SiteRecord existing = store.get(site.key()).orElse(null);
        if (n == null || !SiteLifecycle.canWake(existing, n, service.live(n), now)) {
            return;
        }

        SiteRecord record = store.getOrCreate(site.key(), n.id());
        record.rearm();
        scanLoaded(world, site, record);
        fillLoot(world, site, record, n);
        store.markDirty(site.key());

        Awake state = new Awake(site, now);
        for (GuardianSpec spec : n.guardians()) {
            for (int i = 0; i < spec.amount(); i++) {
                LivingEntity guardian = spawnGuardian(world, site, spec);
                if (guardian != null) {
                    state.guardians.add(guardian.getUniqueId());
                    owners.put(guardian.getUniqueId(), site.key());
                }
            }
        }

        if (state.guardians.isEmpty()) {
            record.markCleared(now);
            return;
        }
        awake.put(site.key(), state);
        playersInside(world, site.box()).forEach(p -> lang.send(p, "natural.wake"));
    }

    private void sleep(Awake state) {
        awake.remove(state.site.key());
        for (UUID id : state.guardians) {
            owners.remove(id);
            Entity entity = plugin.getServer().getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
        state.guardians.clear();
    }

    private void scanLoaded(World world, Site site, SiteRecord record) {
        BoundingBox box = site.box();
        for (int cx = (int) Math.floor(box.getMinX()) >> 4; cx <= (int) Math.floor(box.getMaxX()) >> 4; cx++) {
            for (int cz = (int) Math.floor(box.getMinZ()) >> 4; cz <= (int) Math.floor(box.getMaxZ()) >> 4; cz++) {
                if (world.isChunkLoaded(cx, cz) && !record.scannedChunks().contains(Chunk.getChunkKey(cx, cz))) {
                    scan(record, site, world.getChunkAt(cx, cz));
                }
            }
        }
    }

    /** Los contenedores que hay ahora en ese chunk y dentro de la caja son los de la ruina. */
    private static void scan(SiteRecord record, Site site, Chunk chunk) {
        for (BlockState state : chunk.getTileEntities()) {
            if (state instanceof Container
                    && site.box().contains(state.getX() + 0.5, state.getY() + 0.5, state.getZ() + 0.5)) {
                record.containers().add(SiteRecord.pack(state.getX(), state.getY(), state.getZ()));
            }
        }
        record.scannedChunks().add(Chunk.getChunkKey(chunk.getX(), chunk.getZ()));
    }

    /** Los contenedores de la ruina cargados, vacíos y sin tabla reciben la del YAML. */
    private void fillLoot(World world, Site site, SiteRecord record, NaturalDefinition n) {
        if (n.lootTable() == null) {
            return;
        }
        NamespacedKey tableKey = NamespacedKey.fromString(n.lootTable());
        LootTable table = tableKey == null ? null : plugin.getServer().getLootTable(tableKey);
        if (table == null) {
            return;
        }
        for (long packed : record.containers()) {
            int x = SiteRecord.unpackX(packed);
            int y = SiteRecord.unpackY(packed);
            int z = SiteRecord.unpackZ(packed);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            if (world.getBlockAt(x, y, z).getState() instanceof Container container
                    && container instanceof Lootable lootable
                    && container.getInventory().isEmpty() && !lootable.hasLootTable()) {
                lootable.setLootTable(table, Objects.hash(site.key(), packed)); // fija, distinta en cada cofre
                container.update();
            }
        }
    }

    private LivingEntity spawnGuardian(World world, Site site, GuardianSpec spec) {
        Location spot = SpawnSpots.inBox(world, site.box(), random);
        if (spot == null) {
            return null;
        }
        LivingEntity guardian = null;
        if (spec.mobId() != null) {
            guardian = MobsIntegration.spawnMob(spec.mobId(), spot).orElse(null);
        }
        if (guardian == null) {
            String vanilla = spec.entity() != null ? spec.entity() : spec.fallback();
            EntityType type = entityType(vanilla);
            if (type == null) {
                return null;
            }
            Entity entity = world.spawnEntity(spot, type);
            if (!(entity instanceof LivingEntity living)) {
                entity.remove();
                return null;
            }
            guardian = living;
        }
        if (!guardian.isValid()) {
            return null; // otro plugin canceló la aparición
        }
        MobsIntegration.guard(guardian, spot, guardRadius(site.box()));
        guardian.setPersistent(false);
        guardian.setRemoveWhenFarAway(false);
        if (spec.burnsInDay()) {
            guardian.getPersistentDataContainer().set(burnsKey, PersistentDataType.BOOLEAN, true);
        }
        guardian.getPersistentDataContainer().set(guardianKey, PersistentDataType.STRING, site.key().asString());
        return guardian;
    }

    /**
     * La caja de las piezas: la de la estructura viene inflada 12 bloques cuando se adapta al terreno ({@code bury}...)
     * y dejaría despertar la ruina desde fuera y salir guardianes en la superficie.
     */
    private static BoundingBox piecesBox(GeneratedStructure generated) {
        BoundingBox box = null;
        for (StructurePiece piece : generated.getPieces()) {
            box = box == null ? piece.getBoundingBox().clone() : box.union(piece.getBoundingBox());
        }
        return box != null ? box : generated.getBoundingBox();
    }

    /** De punta a punta de la ruina y un poco más: más lejos, se vuelven. */
    static double guardRadius(BoundingBox box) {
        return Math.clamp(Math.hypot(box.getWidthX(), box.getWidthZ()) + 8, 16, 64);
    }

    private static EntityType entityType(String name) {
        if (name == null) {
            return null;
        }
        try {
            EntityType type = EntityType.valueOf(name.toUpperCase(Locale.ROOT));
            return type.isSpawnable() && type.isAlive() ? type : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private List<Player> playersInside(World world, BoundingBox box) {
        return plugin.getServer().getOnlinePlayers().stream().map(p -> (Player) p)
                .filter(p -> p.getWorld().getUID().equals(world.getUID()) && box.contains(p.getLocation().toVector()))
                .toList();
    }
}
