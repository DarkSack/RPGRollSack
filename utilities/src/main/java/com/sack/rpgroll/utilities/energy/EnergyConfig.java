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
 * {@link #problems()} para el log y {@code /rpgu admin validate}. También trae el balance de los generadores.
 */
public final class EnergyConfig {
    /** Capacidad (RE), transferencia (RE/t) y caudal de fluidos por cara y empuje (mB) de un nivel. */
    public record Tier(long capacity, long transfer, long fluidTransfer) {
    }

    private static final Tier[] DEFAULT_TIERS = {
            new Tier(10_000, 100, 250), new Tier(100_000, 500, 1_000), new Tier(1_000_000, 2_000, 4_000)};

    /** Claves numéricas de los generadores con su valor por defecto (el de la tabla de balance). */
    private static final Map<String, Long> GEN_DEFAULTS = new LinkedHashMap<>();
    static {
        GEN_DEFAULTS.put("coal.re-per-tick", 20L);
        GEN_DEFAULTS.put("coal.ticks-per-item", 1600L);
        GEN_DEFAULTS.put("coal.ticks-per-block", 16000L);
        GEN_DEFAULTS.put("solar.re-per-tick", 4L);
        GEN_DEFAULTS.put("lava.re-per-tick", 40L);
        GEN_DEFAULTS.put("lava.re-per-bucket", 20000L);
        GEN_DEFAULTS.put("combustion.re-per-tick", 100L);
        GEN_DEFAULTS.put("combustion.mb-per-tick", 1L);
        GEN_DEFAULTS.put("biomass.re-per-tick", 10L);
        GEN_DEFAULTS.put("biomass.ticks-per-item", 200L);
    }

    public static final EnergyConfig DEFAULTS = new EnergyConfig(10, 0, DEFAULT_TIERS.clone(), GEN_DEFAULTS, Set.of(),
            List.of());

    private final int intervalTicks;
    private final int lossPercent;
    private final Tier[] tiers;
    private final Map<String, Long> generators;
    private final Set<Material> biomass;
    private final List<String> problems;

    private EnergyConfig(int intervalTicks, int lossPercent, Tier[] tiers, Map<String, Long> generators,
            Set<Material> biomass, List<String> problems) {
        this.intervalTicks = intervalTicks;
        this.lossPercent = lossPercent;
        this.tiers = tiers;
        this.generators = generators;
        this.biomass = biomass;
        this.problems = problems;
    }

    public static EnergyConfig load(ConfigurationSection y) {
        List<String> problems = new ArrayList<>();
        for (String section : List.of("network", "tiers", "tiers.1", "tiers.2", "tiers.3")) {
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
        Map<String, Long> gens = new LinkedHashMap<>();
        GEN_DEFAULTS.forEach((k, def) -> gens.put(k, read(y, k, def, 1, Long.MAX_VALUE, problems)));
        if (gens.get("lava.re-per-bucket") % gens.get("lava.re-per-tick") != 0) { // el quemado sería fraccionario
            problems.add("lava.re-per-bucket");
            gens.put("lava.re-per-bucket", GEN_DEFAULTS.get("lava.re-per-bucket"));
            gens.put("lava.re-per-tick", GEN_DEFAULTS.get("lava.re-per-tick"));
        }
        Set<Material> biomass = new java.util.LinkedHashSet<>();
        for (String name : y.getStringList("biomass.items")) {
            Material m = Material.getMaterial(name.trim().toUpperCase(java.util.Locale.ROOT));
            if (m == null) problems.add("biomass.items." + name); else biomass.add(m);
        }
        return new EnergyConfig(interval, loss, tiers, gens, Set.copyOf(biomass), List.copyOf(problems));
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

    /** Nivel 1..3. */
    public Tier tier(int tier) {
        if (tier < 1 || tier > tiers.length) throw new IllegalArgumentException("nivel sin energía: " + tier);
        return tiers[tier - 1];
    }

    /** Valor numérico de un generador por su clave de {@code energy.yml}, p. ej. {@code coal.re-per-tick}. */
    public long generator(String key) {
        Long v = generators.get(key);
        if (v == null) throw new IllegalArgumentException("clave de generador desconocida: " + key);
        return v;
    }

    /** Ítems orgánicos que quema la biomasa ({@code biomass.items}). */
    public Set<Material> biomassItems() { return biomass; }

    /** Claves inválidas (se usó el valor por defecto). */
    public List<String> problems() { return problems; }
}
