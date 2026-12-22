package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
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
import java.util.Collections;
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

    private static final long RETRY_MILLIS = 60_000;

    private record Place(String trader, String world, double x, double y, double z) {
    }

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
    /** Ejemplar → el nombre que lleva, si no es el de su archivo. */
    private final Map<UUID, String> names = new HashMap<>();
    /** Jugador → cuándo puede volver a aparecerle uno. */
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Set<String> missing = new HashSet<>();
    /** Dónde no dejaron poner un cuerpo → cuándo se vuelve a probar: cada intento es un evento para todos los plugins. */
    private final Map<Place, Long> refused = new HashMap<>();
    private final WorldEvents events;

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
        this.events = new WorldEvents(clock);
    }

    /** Los permanentes guardados. */
    public void load() {
        store.allInstances().forEach(i -> instances.put(i.id(), i));
        stock.keepOnly(instances.keySet());
        tick();
    }

    /** Pone uno que se queda; vacío si no se pudo crear su cuerpo (y entonces no se guarda). */
    public Optional<TraderInstance> place(TraderDef trader, Location at) {
        Optional<TraderInstance> placed = add(trader, at, null);
        placed.ifPresent(store::saveInstance);
        return placed;
    }

    /**
     * Pone uno que se queda, llamado {@code name}, sin guardarlo en la base: lo repone quien lo pide. Vacío también durante el
     * minuto que sigue a no poder ponerlo ahí, así que se puede pedir a menudo.
     */
    public Optional<TraderInstance> stand(TraderDef trader, Location at, String name) {
        if (waits(new Place(trader.id(), at.getWorld().getName(), at.getX(), at.getY(), at.getZ()))) {
            return Optional.empty();
        }
        return add(trader, at, name);
    }

    /** Pone uno de paso, con la duración de su YAML o la de spawn.yml. */
    public Optional<TraderInstance> summon(TraderDef trader, Location at) {
        return summon(trader, at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(), lifeOf(trader));
    }

    /** Con otra duración que la suya. */
    public Optional<TraderInstance> summon(TraderDef trader, Location at, Duration life) {
        return summon(trader, at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(), life);
    }

    private Duration lifeOf(TraderDef trader) {
        return trader.spawn() == null || trader.spawn().lifetime() == null
                ? settings.defaultLifetime() : trader.spawn().lifetime();
    }

    public Duration defaultLifetime() {
        return settings.defaultLifetime();
    }

    private Optional<TraderInstance> summon(TraderDef trader, String worldName, double x, double y, double z,
                                            float yaw, Duration life) {
        Optional<TraderInstance> made = add(trader, worldName, x, y, z, yaw, clock.millis() + life.toMillis(), null);
        made.ifPresent(i -> world.announce(trader, i, true, settings));
        return made;
    }

    private Optional<TraderInstance> add(TraderDef trader, Location at, String name) {
        return add(trader, at.getWorld().getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(), 0, name);
    }

    /** @param name null = el de su archivo */
    private Optional<TraderInstance> add(TraderDef trader, String worldName, double x, double y, double z, float yaw,
                                         long expiresAt, String name) {
        TraderInstance i = new TraderInstance(UUID.randomUUID(), trader.id(), worldName, x, y, z, yaw, clock.millis(),
                expiresAt);
        // Antes de crear el cuerpo: el evento de aparición pregunta si es permanente.
        instances.put(i.id(), i);
        if (name != null) {
            names.put(i.id(), name);
        }
        if (create(trader, i)) {
            return Optional.of(i);
        }
        instances.remove(i.id());
        names.remove(i.id());
        return Optional.empty();
    }

    private boolean create(TraderDef trader, TraderInstance i) {
        String name = names.get(i.id());
        Optional<UUID> entity = world.create(name == null ? trader : trader.named(name), i);
        entity.ifPresentOrElse(e -> {
            bodies.put(i.id(), e);
            refused.remove(place(i));
        }, () -> {
            long now = clock.millis();
            refused.values().removeIf(until -> until <= now);
            refused.put(place(i), now + RETRY_MILLIS);
        });
        return entity.isPresent();
    }

    private static Place place(TraderInstance i) {
        return new Place(i.traderId(), i.world(), i.x(), i.y(), i.z());
    }

    private boolean waits(Place place) {
        return refused.getOrDefault(place, 0L) > clock.millis();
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
        names.remove(instance);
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

    /** ¿Puede ese comerciante atender a quien está en {@code at}? Sin ejemplar (un NPC o una orden), siempre. */
    public boolean attends(TraderVisit visit, Location at) {
        if (visit.instance() == null) {
            return true;
        }
        TraderInstance i = instances.get(visit.instance());
        return i != null && i.world().equals(at.getWorld().getName());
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
                if (!waits(place(i))) {
                    create(trader, i);
                }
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
            if (appear(trader, p, lifeOf(trader))) {
                cooldowns.put(p.player(), now + settings.playerCooldown().toMillis());
            }
        }
    }

    /** Cerca de ese jugador, si hay un sitio bueno y cabe uno más. */
    private boolean appear(TraderDef trader, Near p, Duration life) {
        Spot spot = SpotFinder.find(p.terrain(), trader.spawn(), settings, p.x(), p.y(), p.z(), random).orElse(null);
        if (spot == null || !SpawnRules.withinLimits(new ArrayList<>(instances.values()), settings, p.world(), spot.x(),
                spot.z())) {
            return false;
        }
        float towardsPlayer = (float) Math.toDegrees(Math.atan2(spot.x() - p.x(), p.z() - spot.z()));
        return summon(trader, p.world(), spot.x() + 0.5, spot.y(), spot.z() + 0.5, towardsPlayer, life).isPresent();
    }

    // ---- eventos del mundo

    /** Los que están en marcha ahí. */
    public Set<String> events(String worldName) {
        return events.active(worldName);
    }

    /**
     * Empieza un evento o alarga el que ya está en marcha. Cada comerciante suyo que no esté ahí aparece cerca de algún
     * jugador, y se va con el evento o antes, si su {@code lifetime} es más corta.
     *
     * @return cuántos han aparecido
     */
    public int event(String worldName, String event, Duration d) {
        events.start(worldName, event, d);
        List<Near> near = new ArrayList<>(world.players(settings.maxDistance()));
        near.removeIf(p -> !p.world().equals(worldName));
        Collections.shuffle(near, random);
        int appeared = 0;
        for (TraderDef trader : registry.traders()) {
            if (!broughtBy(trader, event)) {
                continue;
            }
            Duration own = trader.spawn().lifetime();
            Duration life = own == null || own.compareTo(d) > 0 ? d : own;
            TraderInstance here = instances.values().stream().filter(i -> !i.permanent()
                    && i.world().equals(worldName) && i.traderId().equals(trader.id())).findFirst().orElse(null);
            if (here != null) {
                instances.put(here.id(), here.until(Math.max(here.expiresAt(), clock.millis() + life.toMillis())));
            } else if (near.stream().anyMatch(p -> SpawnRules.allowed(trader.spawn().conditions(), p.context().get())
                    && appear(trader, p, life))) {
                appeared++;
            }
        }
        return appeared;
    }

    /** Lo termina ya, y se van los suyos. @return ¿estaba en marcha? */
    public boolean endEvent(String worldName, String event) {
        if (!events.stop(worldName, event)) {
            return false;
        }
        for (TraderInstance i : List.copyOf(instances.values())) {
            TraderDef trader = registry.trader(i.traderId()).orElse(null);
            if (!i.permanent() && i.world().equals(worldName) && trader != null && broughtBy(trader, event)) {
                despawn(i.id());
                world.announce(trader, i, false, settings);
            }
        }
        return true;
    }

    private static boolean broughtBy(TraderDef trader, String event) {
        return trader.spawn() != null && event.equals(trader.spawn().event());
    }

    /** Rehace los cuerpos con el contenido nuevo. El registro ya tiene que estar recargado. */
    public void reload(SpawnSettings settings) {
        this.settings = settings;
        missing.clear();
        refused.clear();
        List.copyOf(bodies.keySet()).forEach(this::removeBody);
        tick();
    }

    public void shutdown() {
        List.copyOf(bodies.keySet()).forEach(this::removeBody);
        instances.clear();
    }
}
