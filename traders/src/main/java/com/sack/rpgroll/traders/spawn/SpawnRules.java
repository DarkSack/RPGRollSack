package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Quién puede aparecer aquí y a quién le toca. */
public final class SpawnRules {

    private SpawnRules() {
    }

    private static boolean in(Set<?> filter, Object value) {
        return filter.isEmpty() || filter.contains(value);
    }

    /** Todo menos la altura y la luz, que dependen del sitio exacto ({@link SpotFinder}). */
    public static boolean allowed(SpawnConditions c, SpawnContext at) {
        return in(c.worlds(), at.world()) && in(c.environments(), at.environment()) && in(c.biomes(), at.biome())
                && (c.structures().isEmpty() || !Collections.disjoint(c.structures(), at.structures()))
                && (c.hours() == null || c.hours().contains(at.worldTick()))
                && in(c.days(), at.day()) && in(c.weather(), at.weather())
                && (c.permission() == null || at.hasPermission().test(c.permission()))
                && at.onlinePlayers() >= c.minPlayers()
                && (c.seasons().isEmpty() || at.season() != null && c.seasons().contains(at.season()))
                && (c.factionNeed() == null
                || at.factionAtLeast().test(c.factionNeed().faction(), c.factionNeed().level()));
    }

    /** Sorteo por rareza entre los que aparecen solos y cumplen. */
    public static Optional<TraderDef> pick(Collection<TraderDef> traders, SpawnContext at, SpawnSettings settings,
                                           RandomGenerator random) {
        List<TraderDef> options = new ArrayList<>();
        double total = 0;
        for (TraderDef t : traders) {
            if (t.spawn() != null && t.spawn().type().natural() && weight(t, settings) > 0
                    && allowed(t.spawn().conditions(), at)) {
                options.add(t);
                total += weight(t, settings);
            }
        }
        double roll = random.nextDouble() * total;
        for (TraderDef t : options) {
            roll -= weight(t, settings);
            if (roll < 0) {
                return Optional.of(t);
            }
        }
        return options.isEmpty() ? Optional.empty() : Optional.of(options.getLast());
    }

    private static double weight(TraderDef t, SpawnSettings settings) {
        return settings.rarities().getOrDefault(t.spawn().rarity(), 0.0);
    }

    /** ¿Cabe uno más ahí? Los permanentes no cuentan. */
    public static boolean withinLimits(Collection<TraderInstance> all, SpawnSettings s, String world, double x,
                                       double z) {
        int global = 0;
        int inWorld = 0;
        int near = 0;
        for (TraderInstance i : all) {
            if (i.permanent()) {
                continue;
            }
            global++;
            if (i.world().equals(world)) {
                inWorld++;
                near += Math.hypot(i.x() - x, i.z() - z) <= s.limitRadius() ? 1 : 0;
            }
        }
        return global < s.maxGlobal() && inWorld < s.maxPerWorld() && near < s.maxInRadius();
    }
}
