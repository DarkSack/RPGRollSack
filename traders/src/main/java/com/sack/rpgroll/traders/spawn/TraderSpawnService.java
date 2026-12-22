package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.SpawnWorld.Near;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.TradeStore;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Los comerciantes que hay en el mundo. Los permanentes están en la base de datos y los de paso solo en memoria; sus
 * cuerpos no se guardan con el mundo, así que tras un cierre en seco no queda ninguno suelto. Solo en el hilo
 * principal.
 */
public final class TraderSpawnService {

    private final TraderRegistry registry;
    private final TradeStore store;
    private final StockService stock;
    private final SpawnWorld world;
    private final Clock clock;
    private final RandomGenerator random;
    private final Logger log;
    private SpawnSettings settings;

    private final Map<UUID, TraderInstance> instances = new LinkedHashMap<>();
    /** Ejemplar → su entidad. */
    private final Map<UUID, UUID> bodies = new HashMap<>();
    /** Jugador → cuándo puede volver a aparecerle uno. */
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Set<String> missing = new HashSet<>();

    public TraderSpawnService(TraderRegistry registry, TradeStore store, StockService stock, SpawnWorld world,
                              SpawnSettings settings, Clock clock, RandomGenerator random, Logger log) {
        this.registry = registry;
        this.store = store;
        this.stock = stock;
        this.world = world;
        this.settings = settings;
        this.clock = clock;
        this.random = random;
        this.log = log;
    }

    /** Los permanentes guardados. */
    public void load() {
        store.allInstances().forEach(i -> instances.put(i.id(), i));
        stock.keepOnly(instances.keySet());
        tick();
    }

    /** Pone uno que se queda; vacío si no se pudo crear su cuerpo (y entonces no se guarda). */
    public Optional<TraderInstance> place(TraderDef trader, Location at) {
        Optional<TraderInstance> placed = add(trader, at, 0);
        placed.ifPresent(store::saveInstance);
        return placed;
    }

    /** Pone uno de paso, con la duración de su YAML o la de spawn.yml. */
    public Optional<TraderInstance> summon(TraderDef trader, Location at) {
        return summon(trader, at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw());
    }

    private Optional<TraderInstance> summon(TraderDef trader, String worldName, double x, double y, double z,
                                            float yaw) {
        Duration life = trader.spawn() == null || trader.spawn().lifetime() == null
                ? settings.defaultLifetime() : trader.spawn().lifetime();
        Optional<TraderInstance> made = add(trader, worldName, x, y, z, yaw, clock.millis() + life.toMillis());
        made.ifPresent(i -> world.announce(trader, i, true, settings));
        return made;
    }

    private Optional<TraderInstance> add(TraderDef trader, Location at, long expiresAt) {
        return add(trader, at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(), expiresAt);
    }

    private Optional<TraderInstance> add(TraderDef trader, String worldName, double x, double y, double z, float yaw,
                                         long expiresAt) {
        TraderInstance i = new TraderInstance(UUID.randomUUID(), trader.id(), worldName, x, y, z, yaw, clock.millis(),
                expiresAt);
        // Antes de crear el cuerpo: el evento de aparición pregunta si es permanente.
        instances.put(i.id(), i);
        if (create(trader, i)) {
            return Optional.of(i);
        }
        instances.remove(i.id());
        return Optional.empty();
    }

    private boolean create(TraderDef trader, TraderInstance i) {
        Optional<UUID> entity = world.create(trader, i);
        entity.ifPresent(e -> bodies.put(i.id(), e));
        return entity.isPresent();
    }

    private void removeBody(UUID instance) {
        UUID entity = bodies.remove(instance);
        if (entity != null) {
            world.remove(entity);
        }
    }

    public boolean despawn(UUID instance) {
        TraderInstance i = instances.remove(instance);
        if (i == null) {
            return false;
        }
        removeBody(instance);
        stock.forget(instance);
        if (i.permanent()) {
            store.deleteInstance(instance);
        }
        return true;
    }

    public Optional<TraderInstance> nearest(Location at, double radius) {
        String name = at.getWorld().getName();
        return instances.values().stream().filter(i -> i.world().equals(name) && distance(i, at) <= radius)
                .min(Comparator.comparingDouble(i -> distance(i, at)));
    }

    /** El de paso más cercano en ese mundo. @param rarities vacío = cualquiera */
    public Optional<TraderInstance> nearest(Location at, Set<String> rarities) {
        String name = at.getWorld().getName();
        return instances.values().stream().filter(i -> !i.permanent() && i.world().equals(name))
                .filter(i -> rarities.isEmpty() || registry.trader(i.traderId()).map(TraderDef::spawn)
                        .filter(s -> rarities.contains(s.rarity())).isPresent())
                .min(Comparator.comparingDouble(i -> distance(i, at)));
    }

    private static double distance(TraderInstance i, Location at) {
        return Math.hypot(Math.hypot(i.x() - at.getX(), i.y() - at.getY()), i.z() - at.getZ());
    }

    public Optional<TraderDef> traderOf(UUID instance) {
        return Optional.ofNullable(instances.get(instance)).flatMap(i -> registry.trader(i.traderId()));
    }

    public boolean permanent(UUID instance) {
        TraderInstance i = instances.get(instance);
        return i != null && i.permanent();
    }

    /** ¿Se cumplen las condiciones del comerciante donde está el jugador? Sin contar altura ni luz. */
    public boolean allowedFor(Player player, TraderDef trader) {
        return trader.spawn() == null || SpawnRules.allowed(trader.spawn().conditions(),
                world.context(player, settings.maxDistance()));
    }

    /** Cada segundo: se van los caducados y vuelven los cuerpos que falten donde hay alguien cerca. */
    public void tick() {
        long now = clock.millis();
        for (TraderInstance i : List.copyOf(instances.values())) {
            TraderDef trader = registry.trader(i.traderId()).orElse(null);
            if (!i.permanent() && (trader == null || now >= i.expiresAt())) {
                despawn(i.id());
                if (trader != null) {
                    world.announce(trader, i, false, settings);
                }
                continue;
            }
            if (trader == null) {
                if (registry.any(i.traderId()).isEmpty() && missing.add(i.traderId())) {
                    log.warning("• Hay comerciantes puestos de " + i.traderId() + ", que ya no existe: no se ven"
                            + " hasta que vuelva su archivo.");
                }
                continue;
            }
            if (!world.chunkLoaded(i)) {
                continue;
            }
            UUID body = bodies.get(i.id());
            if (body != null && world.alive(body)) {
                world.refresh(body);
            } else {
                removeBody(i.id()); // por si la entidad sigue ahí aunque no se la vea: nunca dos cuerpos
                create(trader, i);
            }
        }
    }

    /** Un intento de aparición por jugador. */
    public void naturalPass() {
        if (!settings.enabled()) {
            return;
        }
        long now = clock.millis();
        cooldowns.values().removeIf(until -> until <= now);
        for (Near p : world.players(settings.maxDistance())) {
            if (cooldowns.containsKey(p.player())) {
                continue;
            }
            double roll = random.nextDouble();
            // Buscar el campamento cuesta más que sortear: solo se mira si decide algo.
            if (roll >= settings.chance()
                    && (roll >= settings.chance() * settings.campBoost() || !p.camp().test(settings.campRadius()))) {
                continue;
            }
            TraderDef trader = SpawnRules.pick(registry.traders(), p.context().get(), settings, random).orElse(null);
            if (trader == null) {
                continue;
            }
            Spot spot = SpotFinder.find(p.terrain(), trader.spawn(), settings, p.x(), p.y(), p.z(), random)
                    .orElse(null);
            if (spot == null || !SpawnRules.withinLimits(new ArrayList<>(instances.values()), settings, p.world(),
                    spot.x(), spot.z())) {
                continue;
            }
            float towardsPlayer = (float) Math.toDegrees(Math.atan2(spot.x() - p.x(), p.z() - spot.z()));
            if (summon(trader, p.world(), spot.x() + 0.5, spot.y(), spot.z() + 0.5, towardsPlayer).isPresent()) {
                cooldowns.put(p.player(), now + settings.playerCooldown().toMillis());
            }
        }
    }

    /** Rehace los cuerpos con el contenido nuevo. El registro ya tiene que estar recargado. */
    public void reload(SpawnSettings settings) {
        this.settings = settings;
        missing.clear();
        List.copyOf(bodies.keySet()).forEach(this::removeBody);
        tick();
    }

    public void shutdown() {
        List.copyOf(bodies.keySet()).forEach(this::removeBody);
        instances.clear();
    }
}
