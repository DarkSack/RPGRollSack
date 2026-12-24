package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.mobs.attack.AttackRunner;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.encounter.AltarCheck.Reason;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.overhaul.action.OverhaulActions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

/** Las peleas de altar: las abre, dice quién participa y quién cobra, y las limpia al acabar. */
public class EncounterService {

    public enum End {
        WON, ABANDONED, TIME, STOPPED
    }

    private static final long COUNTDOWN_MILLIS = 5000;
    private static final long EMPTY_MILLIS = 15_000;
    private static final long UNREACHABLE_MILLIS = 10_000;
    private static final int MAX_EXTRA_PLAYERS = 7;
    /** El camino se calcula cada tantas pasadas (2 s): es lo caro. */
    private static final int PATH_EVERY = 4;
    private static final int BORDER_POINTS = 96;
    private static final int BORDER_PARTS = 4;

    private final EncounterManager altars;
    private final MobEngine engine;
    private final Function<String, Optional<MobDefinition>> mobs;
    private final ArenaGround ground;
    private final Offerings offerings;
    private final BossCooldowns cooldowns;
    private final Function<Location, Set<String>> regions;
    private final ToDoubleFunction<Location> difficulty;
    private final DoubleUnaryOperator damage;
    private final Supplier<EncounterLimits> limits;
    private final BooleanSupplier enabled;
    private final Supplier<Collection<? extends Player>> online;
    private final LangManager lang;
    private final LongSupplier clock;
    private final List<Encounter> active = new ArrayList<>();

    public EncounterService(EncounterManager altars, MobEngine engine, Function<String, Optional<MobDefinition>> mobs,
            ArenaGround ground, Offerings offerings, BossCooldowns cooldowns, Function<Location, Set<String>> regions,
            ToDoubleFunction<Location> difficulty, DoubleUnaryOperator damage, Supplier<EncounterLimits> limits, BooleanSupplier enabled,
            Supplier<Collection<? extends Player>> online, LangManager lang, LongSupplier clock) {
        this.altars = altars;
        this.engine = engine;
        this.mobs = mobs;
        this.ground = ground;
        this.offerings = offerings;
        this.cooldowns = cooldowns;
        this.regions = regions;
        this.difficulty = difficulty;
        this.damage = damage;
        this.limits = limits;
        this.enabled = enabled;
        this.online = online;
        this.lang = lang;
        this.clock = clock;
    }

    public boolean enabled() {
        return enabled.getAsBoolean();
    }

    public Collection<Encounter> active() {
        return List.copyOf(active);
    }

    public BossCooldowns cooldowns() {
        return cooldowns;
    }

    // ============ Empezar ============

    /** Gasta la ofrenda de la mano principal y abre la pelea, o dice por qué no y no toca nada. */
    public Optional<Reason> start(Player player, EncounterDefinition altar, Block block) {

        Location center = block.getLocation().add(0.5, 1, 0.5);
        double nearest = active.stream().filter(fight -> fight.center.getWorld().equals(block.getWorld()))
                .mapToDouble(fight -> fight.distance(center)).min().orElse(Double.MAX_VALUE);
        Optional<Reason> closed = AltarCheck.reason(altar, new AltarCheck.Site(biome(block), block.getY(),
                block.getWorld().isDayTime(), regions.apply(center),
                ground.openShare(block, altar.radius(), altar.minOpenHeight()), nearest, active.size(),
                !altar.allowProtected() && ground.covered(block, altar.radius()), cooldowns.left(player, altar)),
                limits.get().maxActive());
        if (closed.isPresent()) {
            return closed;
        }

        ItemStack offering = offerings.of(altar);
        ItemStack hand = player.getInventory().getItemInMainHand();
        hand.setAmount(hand.getAmount() - altar.offeringAmount());
        open(new Encounter(altar, center, offering, clock.getAsLong()));
        return Optional.empty();
    }

    /** Sin altar, ofrenda ni comprobaciones: la de un administrador. */
    public void startHere(EncounterDefinition altar, Location at) {
        open(new Encounter(altar, at.clone(), null, clock.getAsLong()));
    }

    private void open(Encounter fight) {
        active.add(fight);
        fight.center.getWorld().playSound(fight.center, "block.respawn_anchor.charge", 2, 0.6f);
        tell(fight, "boss.begins", "seconds", COUNTDOWN_MILLIS / 1000);
    }

    String biome(Block block) {
        return ground.biome(block);
    }

    private void appear(Encounter fight) {

        List<Player> group = participants(fight);
        if (group.isEmpty()) {
            stop(fight, End.ABANDONED);
            return;
        }
        LivingEntity boss = mobs.apply(fight.definition.mobId())
                .flatMap(mob -> engine.spawnMob(mob, ground.spot(fight.center))).orElse(null);
        if (boss == null) {
            stop(fight, End.STOPPED);
            return;
        }
        boss.setPersistent(false);
        boss.setRemoveWhenFarAway(false);
        fight.boss = boss;

        AttributeInstance health = VariantApplier.instance(boss, "max_health");
        double factor = difficulty.applyAsDouble(fight.center);
        engine.getState(boss.getUniqueId()).ifPresent(state -> state.damageFactor(damage.applyAsDouble(factor)));
        double wanted = health.getBaseValue() * factor
                * (1 + Math.min(MAX_EXTRA_PLAYERS, group.size() - 1) * fight.definition.healthPerExtraPlayer());
        health.setBaseValue(wanted);
        // El juego no pasa de cierta vida (1024 de fábrica): lo que falte se lo quita al daño.
        fight.toughness = Math.max(1, wanted / health.getValue());
        boss.setHealth(health.getValue());
        engine.refreshBar(boss, group);
    }

    // ============ Quién ============

    /** Los que están dentro, vivos y en supervivencia o aventura. */
    public List<Player> participants(Encounter fight) {
        return fight.center.getWorld().getPlayers().stream()
                .filter(player -> AttackRunner.fights(player) && fight.inside(player.getLocation())).toList();
    }

    /** Su golpe no cuenta, y sin decírselo parece un fallo. */
    void warnOutside(Encounter fight, Player player) {
        if (AttackRunner.fights(player) && !fight.inside(player.getLocation())) {
            player.sendActionBar(lang.component("boss.outside"));
        }
    }

    public Optional<Encounter> of(Entity boss) {
        return active.stream().filter(fight -> fight.boss != null
                && fight.boss.getUniqueId().equals(boss.getUniqueId())).findFirst();
    }

    /** Los únicos con los que pelea esa criatura; {@code null} si no es el jefe de un altar. */
    public Collection<Player> playersOf(LivingEntity mob) {
        return active.isEmpty() ? null : of(mob).map(this::participants).orElse(null);
    }

    // ============ Durante ============

    /** Cada 10 ticks. */
    public void tick() {
        for (Encounter fight : active()) {
            tick(fight, clock.getAsLong());
        }
    }

    private void tick(Encounter fight, long now) {

        fight.passes++;
        if (fight.boss == null) {
            border(fight);
            if (now - fight.startedMillis >= COUNTDOWN_MILLIS) {
                appear(fight);
            }
            return;
        }

        List<Player> group = participants(fight);
        if (!fight.boss.isValid()) {
            stop(fight, group.isEmpty() ? End.ABANDONED : End.STOPPED);
            return;
        }
        if (now - fight.startedMillis >= limits.get().maxMinutes() * 60_000L) {
            stop(fight, End.TIME);
            return;
        }
        engine.refreshBar(fight.boss, group);
        if (group.isEmpty()) {
            if (fight.emptySinceMillis == 0) {
                fight.emptySinceMillis = now;
            } else if (now - fight.emptySinceMillis >= EMPTY_MILLIS) {
                stop(fight, End.ABANDONED);
            }
            return;
        }
        fight.emptySinceMillis = 0;
        border(fight);
        if (!fight.inside(fight.boss.getLocation())) {
            fight.boss.teleport(airborne(fight) ? above(fight) : ground.spot(fight.center));
        }
        if (fight.passes % PATH_EVERY == 0) {
            chase(fight, group, now);
        }
    }

    private boolean airborne(Encounter fight) {
        return engine.getState(fight.boss.getUniqueId()).filter(ActiveMobState::airborne).isPresent();
    }

    /** Sobre el centro, a la altura que llevaba. */
    private static Location above(Encounter fight) {
        Location at = fight.center.clone();
        at.setY(Math.clamp(fight.boss.getLocation().getY(), at.getY(), at.getY() + Encounter.HEIGHT - 2));
        return at;
    }

    /** Donde pelea ese jefe, o {@code null} si no es de un altar. */
    public com.sack.rpgroll.mobs.flight.FlightService.Arena arenaOf(LivingEntity mob) {
        return of(mob).map(fight -> new com.sack.rpgroll.mobs.flight.FlightService.Arena(fight.center(),
                fight.definition.radius())).orElse(null);
    }

    /** Si lleva un rato sin camino hasta nadie, va él. */
    private void chase(Encounter fight, List<Player> group, long now) {

        // Volando no tiene camino hasta nadie, y no es que no llegue.
        if (airborne(fight) || group.stream().anyMatch(player -> ground.reaches(fight.boss, player))) {
            fight.unreachableSinceMillis = 0;
        } else if (fight.unreachableSinceMillis == 0) {
            fight.unreachableSinceMillis = now;
        } else if (now - fight.unreachableSinceMillis >= UNREACHABLE_MILLIS) {
            fight.unreachableSinceMillis = 0;
            Location from = fight.boss.getLocation();
            group.stream().min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(from)))
                    .ifPresent(player -> ground.visit(fight.boss, player));
        }
    }

    /** Una cuarta parte del borde en cada pasada, siguiendo el suelo. */
    private void border(Encounter fight) {

        Particle particle = OverhaulActions.particle(fight.definition.borderParticle());
        if (particle == null) {
            return;
        }
        for (int i = fight.passes % BORDER_PARTS; i < BORDER_POINTS; i += BORDER_PARTS) {
            double angle = Math.PI * 2 * i / BORDER_POINTS;
            double x = fight.center.getX() + Math.cos(angle) * fight.definition.radius();
            double z = fight.center.getZ() + Math.sin(angle) * fight.definition.radius();
            fight.center.getWorld().spawnParticle(particle, x, ground.surface(fight.center, x, z) + 0.3, z, 1, 0, 0, 0,
                    0);
        }
    }

    /** Le ha quitado {@code damage} puntos de vida. */
    void hurt(Encounter fight, Player player, double damage) {
        AttributeInstance health = VariantApplier.instance(fight.boss, "max_health");
        fight.contribution.merge(player.getUniqueId(),
                Math.min(damage, fight.boss.getHealth()) / health.getValue(), Double::sum);
    }

    // ============ Acabar ============

    /** Ha muerto: apunta quién cobra antes de que se reparta. */
    void won(Encounter fight) {

        Set<UUID> winners = new HashSet<>();
        for (Player player : online.get()) {
            Double share = fight.contribution.get(player.getUniqueId());
            if (share == null) {
                continue;
            }
            long left = cooldowns.left(player, fight.definition);
            if (share * 100 < fight.definition.minContribution()) {
                lang.send(player, "boss.too_little", "percent", format(fight.definition.minContribution()));
            } else if (left > 0) {
                lang.send(player, "boss.still_waiting", "minutes", minutes(left));
            } else {
                winners.add(player.getUniqueId());
                cooldowns.start(player, fight.definition);
                lang.send(player, "boss.won", "boss", name(fight));
            }
        }
        engine.getState(fight.boss.getUniqueId()).ifPresent(state -> state.winners(winners));
        active.remove(fight);
    }

    public void stop(Encounter fight, End end) {

        active.remove(fight);
        if (fight.boss != null) {
            engine.forget(fight.boss);
            fight.boss.remove();
        }
        if (end == End.STOPPED && fight.offering != null) {
            fight.center.getWorld().dropItem(fight.center, fight.offering);
        }
        tell(fight, "boss." + end.name().toLowerCase(java.util.Locale.ROOT));
    }

    public void stopAll() {
        active().forEach(fight -> stop(fight, End.STOPPED));
    }

    /** Cada pelea relee su altar; si ya no existe él o su jefe, se acaba y devuelve la ofrenda. */
    public void reload() {
        for (Encounter fight : active()) {
            EncounterDefinition altar = altars.get(fight.definition.id()).orElse(null);
            if (altar == null || !enabled() || mobs.apply(altar.mobId()).isEmpty()) {
                stop(fight, End.STOPPED);
            } else {
                fight.definition = altar;
            }
        }
    }

    // ============ Textos ============

    /** A los que están cerca, también justo fuera. */
    private void tell(Encounter fight, String key, Object... extra) {
        Object[] values = new Object[extra.length + 2];
        values[0] = "boss";
        values[1] = name(fight);
        System.arraycopy(extra, 0, values, 2, extra.length);
        for (Player player : fight.center.getWorld().getPlayers()) {
            if (fight.distance(player.getLocation()) <= fight.definition.radius() * 2) {
                lang.send(player, key, values);
            }
        }
    }

    private String name(Encounter fight) {
        return name(fight.definition);
    }

    public String name(EncounterDefinition altar) {
        return mobs.apply(altar.mobId()).map(MobDefinition::displayName).orElse(altar.mobId());
    }

    static long minutes(long millis) {
        return (millis + 59_999) / 60_000;
    }

    private static String format(double number) {
        return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
    }

}
