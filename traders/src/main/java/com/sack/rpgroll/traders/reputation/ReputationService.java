package com.sack.rpgroll.traders.reputation;

import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.ReputationSettings.Level;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.storage.ReputationRow;
import com.sack.rpgroll.traders.storage.TradeStore;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Los puntos de cada jugador con cada comerciante y cada facción. Solo en el hilo principal.
 * <p>
 * shortcut: todas las filas en memoria, como la demanda y los usos; cargar por jugador si la tabla llega a pesar.
 */
public final class ReputationService {

    private static final double DAY = Duration.ofDays(1).toMillis();

    /** Un cambio de nivel. */
    public record Change(UUID player, Target target, Level from, Level to) {
    }

    public record Standing(Target target, double points, Level level) {
    }

    private static final Comparator<Standing> ORDER = Comparator
            .comparing((Standing s) -> s.target().kind() != Target.Kind.FACTION)
            .thenComparing(Comparator.comparingDouble(Standing::points).reversed()).thenComparing(s -> s.target().id());

    private final TradeStore store;
    private final Clock clock;
    private final ZoneId zone;
    private final Supplier<ReputationSettings> settings;
    private final TraderRegistry registry;
    private final Consumer<Change> onLevel;
    /** Concurrente solo porque PlaceholderAPI puede leerlo desde otro hilo. */
    private final Map<UUID, Map<Target, ReputationRow>> rows = new ConcurrentHashMap<>();
    private FactionLink link = FactionLink.NONE;

    public ReputationService(TradeStore store, Clock clock, ZoneId zone, Supplier<ReputationSettings> settings,
                             TraderRegistry registry, Consumer<Change> onLevel) {
        this.store = store;
        this.clock = clock;
        this.zone = zone;
        this.settings = settings;
        this.registry = registry;
        this.onLevel = onLevel;
    }

    /** Los ajustes de ahora: cambian con el reload. */
    public ReputationSettings settings() {
        return settings.get();
    }

    public void load() {
        rows.clear();
        for (ReputationRow r : store.allReputation()) {
            Target.ofKey(r.target()).ifPresent(t -> of(r.player()).put(t, r));
        }
    }

    /** Ascension se enlaza un tick después de arrancar. */
    public void link(FactionLink link) {
        this.link = link;
    }

    private Map<Target, ReputationRow> of(UUID player) {
        return rows.computeIfAbsent(player, p -> new ConcurrentHashMap<>());
    }

    private Optional<ReputationRow> row(UUID player, Target target) {
        return Optional.ofNullable(rows.getOrDefault(player, Map.of()).get(target));
    }

    /** El comerciante o la facción con ese id. */
    public Optional<Target> target(String id) {
        return registry.trader(id).map(t -> Target.trader(id))
                .or(() -> registry.faction(id).map(f -> Target.faction(id)));
    }

    public double points(UUID player, Target target) {
        return row(player, target).map(this::recovered).orElse(0.0);
    }

    /** Con la tienda cerrada no hay cómo recuperarse comerciando: los puntos vuelven solos hasta que abre. */
    private double recovered(ReputationRow r) {
        ReputationSettings s = settings.get();
        if (!s.levelAt(r.points()).closed()) {
            return r.points();
        }
        double days = Math.max(0, clock.millis() - r.updatedAt()) / DAY; // reloj atrasado: no ha pasado tiempo
        return Math.min(s.opensAt(), r.points() + days * s.recoveryPerDay());
    }

    public Level level(UUID player, Target target) {
        return settings.get().levelAt(points(player, target));
    }

    /** ¿Tiene ese nivel o uno mejor? Con algo que no existe (el nivel, el comerciante o la facción), nunca. */
    public boolean atLeast(UUID player, Target target, String level) {
        return exists(target) && settings.get().atLeast(points(player, target), level);
    }

    private boolean exists(Target target) {
        return target(target.id()).filter(target::equals).isPresent();
    }

    /** El de su nivel con el comerciante, sin contar a la facción ({@link #factionDiscount}). */
    public double discount(UUID player, TraderDef trader) {
        return level(player, Target.trader(trader.id())).discount();
    }

    /** El nivel con ese id. */
    public Optional<Level> named(String id) {
        return settings.get().level(id);
    }

    /** Los que conoce y siguen en el contenido: primero las facciones, y en cada grupo del mejor trato al peor. */
    public List<Standing> standings(UUID player) {
        return rows.getOrDefault(player, Map.of()).keySet().stream()
                .filter(this::exists)
                .map(t -> new Standing(t, points(player, t), level(player, t)))
                .sorted(ORDER).toList();
    }

    /** ¿Se niega a comerciar con él? Por el propio comerciante o por su facción. */
    public boolean closed(UUID player, TraderDef trader) {
        return level(player, Target.trader(trader.id())).closed() || registry.factionOf(trader)
                .map(f -> level(player, Target.faction(f.id())).closed()).orElse(false);
    }

    /** Un intercambio hecho {@code times} veces. */
    public void traded(UUID player, TraderDef trader, TradeDef trade, double unitPrice, int times) {
        ReputationSettings s = settings.get();
        add(player, Target.trader(trader.id()), (s.perTrade() + s.perMoney() * unitPrice) * times, true);
        trade.reputation().forEach((id, points) -> target(id).ifPresent(t -> add(player, t, points * times, true)));
    }

    /** Los comerciantes a cuya tienda ha entrado y siguen en el contenido. */
    public List<TraderDef> known(UUID player) {
        Map<Target, ReputationRow> mine = rows.getOrDefault(player, Map.of());
        return registry.traders().stream().filter(t -> {
            ReputationRow r = mine.get(Target.trader(t.id()));
            return r != null && r.greetedDay() != Long.MIN_VALUE;
        }).toList();
    }

    /** La visita; solo cuenta la primera del día. Se apunta aunque no dé puntos: así sale en su catálogo. */
    public void greeted(UUID player, TraderDef trader) {
        Target target = Target.trader(trader.id());
        double points = settings.get().dailyGreeting();
        ReputationRow r = current(player, target);
        long today = today();
        if (r.greetedDay() >= today) {
            return;
        }
        put(target, new ReputationRow(player, r.target(), r.points(), r.updatedAt(), r.day(), r.dayGain(), today));
        add(player, target, points, false);
    }

    public void quest(UUID player, String questId) {
        for (ReputationSettings.QuestRule q : settings.get().quests()) {
            if (q.matches(questId)) {
                target(q.target()).ifPresent(t -> add(player, t, q.points(), false));
            }
        }
    }

    /** Lo que da o quita un contrato: no cuenta para el tope de comerciar. */
    public void grant(UUID player, Target target, double points) {
        add(player, target, points, false);
    }

    /** Lo pone un admin: ni reparte a la facción ni toca Ascension. */
    public void set(UUID player, Target target, double points) {
        ReputationRow r = current(player, target);
        save(target, r, clamp(points), r.dayGain());
    }

    private long today() {
        return LocalDate.ofInstant(clock.instant(), zone).toEpochDay();
    }

    private double clamp(double points) {
        return Math.clamp(points, settings.get().min(), settings.get().max());
    }

    /** La fila de ahora: recuperada, y con el tope a cero si ya es otro día (nunca porque el reloj vaya hacia atrás). */
    private ReputationRow current(UUID player, Target target) {
        long today = today();
        long now = clock.millis();
        return row(player, target)
                .map(r -> new ReputationRow(player, r.target(), recovered(r), now, Math.max(today, r.day()),
                        today > r.day() ? 0 : r.dayGain(), r.greetedDay()))
                .orElseGet(() -> new ReputationRow(player, target.key(), 0, now, today, 0, Long.MIN_VALUE));
    }

    /** @param trading lo que suma cuenta para {@code daily-cap}; lo que resta no tiene tope */
    private void add(UUID player, Target target, double points, boolean trading) {
        ReputationRow r = current(player, target);
        double wanted = trading && points > 0
                ? Math.min(points, Math.max(0, settings.get().dailyCap() - r.dayGain())) : points;
        double after = clamp(r.points() + wanted);
        double change = after - r.points();
        if (change == 0) {
            return;
        }
        save(target, r, after, r.dayGain() + (trading ? Math.max(0, change) : 0));
        if (target.kind() == Target.Kind.TRADER) {
            registry.trader(target.id()).flatMap(registry::factionOf).ifPresent(f ->
                    add(player, Target.faction(f.id()), change * settings.get().factionShare(), false));
            return;
        }
        // Ascension cuenta en enteros: la diferencia entre las partes enteras no pierde los decimales.
        int whole = (int) (Math.floor(after) - Math.floor(r.points()));
        if (whole != 0) {
            registry.faction(target.id()).filter(this::linked).ifPresent(f -> link.add(player, f.ascension(), whole));
        }
    }

    /** ¿Está en Ascension? Entonces el descuento de la facción lo pone Ascension. */
    public boolean linked(FactionDef faction) {
        return faction.ascension() != null && link.exists(faction.ascension());
    }

    /** El de una facción de Traders; 0 si no es de Traders o si lo pone Ascension. */
    public double factionDiscount(UUID player, String faction) {
        return registry.faction(faction).filter(f -> !linked(f))
                .map(f -> level(player, Target.faction(f.id())).discount()).orElse(0.0);
    }

    /** Con qué facción preguntar a {@code Prices} por este comerciante; null si no tiene. */
    public String priceFaction(TraderDef trader) {
        return registry.factionOf(trader).map(f -> linked(f) ? f.ascension() : f.id()).orElse(null);
    }

    /** Facciones mal enlazadas, para avisar al admin. Sin Ascension no hay nada que enlazar. */
    public List<String> linkProblems() {
        if (link == FactionLink.NONE) {
            return List.of();
        }
        return registry.factions().stream().filter(f -> !linked(f)).map(f -> f.ascension() != null
                ? "factions/" + f.id() + ": en RPGRoll-Ascension no hay ninguna facción '" + f.ascension()
                        + "'; usa su propio descuento."
                : link.exists(f.id()) ? "factions/" + f.id() + ": RPGRoll-Ascension tiene otra con el mismo id y se"
                        + " sumarían los dos descuentos: enlázala con ascension-faction: " + f.id()
                        + " o cámbiale el id." : null).filter(Objects::nonNull).toList();
    }

    private void save(Target target, ReputationRow before, double points, double dayGain) {
        put(target, new ReputationRow(before.player(), before.target(), points, before.updatedAt(), before.day(), dayGain,
                before.greetedDay()));
        Level from = settings.get().levelAt(before.points());
        Level to = settings.get().levelAt(points);
        if (!from.equals(to)) {
            onLevel.accept(new Change(before.player(), target, from, to));
        }
    }

    private void put(Target target, ReputationRow r) {
        of(r.player()).put(target, r);
        store.saveReputation(r);
    }
}
