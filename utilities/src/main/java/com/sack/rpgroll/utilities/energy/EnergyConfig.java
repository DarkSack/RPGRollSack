package com.sack.rpgroll.utilities.energy;

import org.bukkit.configuration.ConfigurationSection;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que se lee de {@code energy.yml}. Un valor inválido no se usa: queda el de por defecto y su clave va a
 * {@link #problems()} para el log y {@code /rpgu admin validate}. Las cifras de los generadores están en blocks/.
 */
public final class EnergyConfig {
    /** Capacidad (RE), transferencia (RE/t) y caudal de fluidos por cara y empuje (mB) de un nivel. */
    public record Tier(long capacity, long transfer, long fluidTransfer) {
    }

    private static final Tier[] DEFAULT_TIERS = {
            new Tier(10_000, 100, 250), new Tier(100_000, 500, 1_000), new Tier(1_000_000, 2_000, 4_000),
            new Tier(10_000_000, 10_000, 16_000), new Tier(100_000_000, 50_000, 64_000)};

    /** Las secciones de los generadores de antes, que ahora son archivos de blocks/. */
    private static final List<String> LEGACY = List.of("coal", "solar", "lava", "combustion", "biomass");

    public static final EnergyConfig DEFAULTS = new EnergyConfig(10, 0, DEFAULT_TIERS.clone(), List.of(), List.of());

    private final int intervalTicks;
    private final int lossPercent;
    private final Tier[] tiers;
    private final List<String> legacy;
    private final List<String> problems;

    private EnergyConfig(int intervalTicks, int lossPercent, Tier[] tiers, List<String> legacy, List<String> problems) {
        this.intervalTicks = intervalTicks;
        this.lossPercent = lossPercent;
        this.tiers = tiers;
        this.legacy = legacy;
        this.problems = problems;
    }

    public static EnergyConfig load(ConfigurationSection y) {
        List<String> problems = new ArrayList<>();
        for (String section : List.of("network", "tiers", "tiers.1", "tiers.2", "tiers.3", "tiers.4", "tiers.5")) {
            if (y.contains(section) && !y.isConfigurationSection(section)) problems.add(section);
        }
        int interval = (int) read(y, "network.interval-ticks", 10, 1, Integer.MAX_VALUE, problems);
        int loss = (int) read(y, "network.loss-percent", 0, 0, 100, problems);
        Tier[] tiers = new Tier[DEFAULT_TIERS.length];
        for (int i = 0; i < tiers.length; i++) {
            String k = "tiers." + (i + 1) + ".";
            tiers[i] = new Tier(read(y, k + "capacity", DEFAULT_TIERS[i].capacity(), 1, Long.MAX_VALUE, problems),
                    read(y, k + "transfer", DEFAULT_TIERS[i].transfer(), 1, Long.MAX_VALUE, problems),
                    read(y, k + "fluid-transfer", DEFAULT_TIERS[i].fluidTransfer(), 1, Long.MAX_VALUE, problems));
        }
        List<String> legacy = y.getKeys(false).stream().filter(LEGACY::contains).toList();
        return new EnergyConfig(interval, loss, tiers, legacy, List.copyOf(problems));
    }

    /** Un entero en [min, max]; ausente da el de por defecto sin queja, inválido lo da y lo anota. */
    private static long read(ConfigurationSection y, String key, long def, long min, long max, List<String> problems) {
        if (!y.contains(key)) return def;
        Object raw = y.get(key);
        if ((raw instanceof Integer || raw instanceof Long) && ((Number) raw).longValue() >= min
                && ((Number) raw).longValue() <= max) {
            return ((Number) raw).longValue();
        }
        problems.add(key);
        return def;
    }

    /** Cada cuántos ticks reparte la red ({@code network.interval-ticks}). */
    public int intervalTicks() { return intervalTicks; }

    /** Pérdida por transferencia, 0..100 ({@code network.loss-percent}). */
    public int lossPercent() { return lossPercent; }

    /** Nivel 1..5. */
    public Tier tier(int tier) {
        if (tier < 1 || tier > tiers.length) throw new IllegalArgumentException("nivel sin energía: " + tier);
        return tiers[tier - 1];
    }

    /** Las secciones de generadores de antes que trae el archivo, en su orden: ya no se usan y se avisa de ellas. */
    public List<String> legacy() { return legacy; }

    /** Claves inválidas (se usó el valor por defecto). */
    public List<String> problems() { return problems; }
}
