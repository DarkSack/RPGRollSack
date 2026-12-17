package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

/**
 * Cómo se esconde una criatura: la sección {@code hide:} de un rasgo y, encima, la de la variante, que solo
 * cambia las claves que escribe. Sin {@code reveal} sale al fijar objetivo, a la distancia de la vanilla; con
 * {@code reveal} es una emboscada. Las claves sin escribir valen lo de {@link #LEGACY}.
 *
 * @param onBlocks     materiales, {@code #etiquetas} o {@link #ANY}
 * @param disguise     bloques con los que se tapa, de abajo arriba, con sus estados: {@code snow[layers=3]}
 * @param replace      o en vez de eso, dentro de bloques que ya estaban; {@code null} = no
 * @param needsModel   sin modelo 3D puesto no se esconde
 * @param returnAfter  segundos sin objetivo para volver a esconderse; 0 = no vuelve
 */
public record HideSettings(
        List<String> onBlocks,
        boolean inWater,
        List<String> disguise,
        Replace replace,
        boolean needsModel,
        boolean still,
        boolean silent,
        boolean burnsInDay,
        boolean alignToBlock,
        double invisibleSeconds,
        String animation,
        Particle particle,
        Material particleBlock,
        int particleCount,
        double particleEverySeconds,
        double particleDistance,
        double particleHeight,
        double particleSpread,
        Reveal reveal,
        double returnAfter,
        double settleSeconds) {

    /** En {@code on-blocks}: cualquier bloque sólido. */
    public static final String ANY = "ANY";

    /**
     * Ocupa el sitio de una columna que ya estaba, como un tronco, y al salir se la lleva un rato.
     *
     * @param height   cuántos bloques, uno sobre otro
     * @param radius   hasta dónde la busca
     * @param toppedBy en qué tiene que acabar la columna (hojas: un árbol y no un pilar); vacío = en lo que sea
     * @param seconds  lo que tardan en volver
     */
    public record Replace(List<String> blocks, int height, int radius, List<String> toppedBy, double seconds) {

        static final Replace DEFAULTS = new Replace(List.of(), 1, 6, List.of(), 10);

        public Replace {
            blocks = List.copyOf(blocks);
            toppedBy = List.copyOf(toppedBy);
            radius = Math.min(radius, 12);
        }

        private static Replace from(ConfigurationSection s, Replace base) {
            return new Replace(
                    s.isSet("blocks") ? s.getStringList("blocks") : base.blocks(),
                    Math.max(1, s.getInt("height", base.height())),
                    s.getInt("radius", base.radius()),
                    s.isSet("topped-by") ? s.getStringList("topped-by") : base.toppedBy(),
                    s.getDouble("seconds", base.seconds()));
        }
    }

    /** Cómo sale de la emboscada. */
    public record Reveal(
            double distance,
            double sneakingDistance,
            boolean lineOfSight,
            boolean onDamage,
            boolean onClick,
            boolean attack,
            String animation,
            double animationSeconds) {

        static final Reveal DEFAULTS = new Reveal(4, 2.5, true, true, true, true, null, 0.6);

        private static Reveal from(ConfigurationSection s, Reveal base) {
            return new Reveal(
                    s.getDouble("distance", base.distance()),
                    s.getDouble("sneaking-distance", base.sneakingDistance()),
                    s.getBoolean("line-of-sight", base.lineOfSight()),
                    s.getBoolean("on-damage", base.onDamage()),
                    s.getBoolean("on-click", base.onClick()),
                    s.getBoolean("attack", base.attack()),
                    s.getString("animation", base.animation()),
                    s.getDouble("animation-seconds", base.animationSeconds()));
        }
    }

    /** Lo que hacía {@code hide} en la 1.2.0. */
    public static final HideSettings LEGACY = new HideSettings(List.of(), false, List.of(), null, false, false, false, true, false, 2,
            null, null, null, 3, 0, 48, 0, 0.3, null, 10, 0);

    public HideSettings {
        onBlocks = List.copyOf(onBlocks);
        disguise = List.copyOf(disguise);
    }

    /** @param owner quién lo escribe ({@code rasgo 'burrow'}), para el mensaje de error */
    public static HideSettings from(ConfigurationSection s, HideSettings base, String owner) {
        ConfigurationSection reveal = s.getConfigurationSection("reveal");
        ConfigurationSection replace = s.getConfigurationSection("replace");
        return new HideSettings(
                s.isSet("on-blocks") ? s.getStringList("on-blocks") : base.onBlocks(),
                s.getBoolean("in-water", base.inWater()),
                s.isSet("disguise") ? s.getStringList("disguise") : base.disguise(),
                replace == null ? base.replace()
                        : Replace.from(replace, base.replace() == null ? Replace.DEFAULTS : base.replace()),
                s.getBoolean("needs-model", base.needsModel()),
                s.getBoolean("still", base.still()),
                s.getBoolean("silent", base.silent()),
                s.getBoolean("burns-in-day", base.burnsInDay()),
                s.getBoolean("align-to-block", base.alignToBlock()),
                s.getDouble("invisible-seconds", base.invisibleSeconds()),
                s.getString("animation", base.animation()),
                s.isSet("particle") ? particle(s.getString("particle"), owner) : base.particle(),
                s.isSet("particle-block") ? block(s.getString("particle-block"), owner) : base.particleBlock(),
                s.getInt("particle-count", base.particleCount()),
                s.getDouble("particle-every-seconds", base.particleEverySeconds()),
                s.getDouble("particle-distance", base.particleDistance()),
                s.getDouble("particle-height", base.particleHeight()),
                s.getDouble("particle-spread", base.particleSpread()),
                reveal == null ? base.reveal()
                        : Reveal.from(reveal, base.reveal() == null ? Reveal.DEFAULTS : base.reveal()),
                s.getDouble("return-after", base.returnAfter()),
                s.getDouble("settle-seconds", base.settleSeconds()));
    }

    private static Particle particle(String name, String owner) {
        try {
            return Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(owner + ": no existe la partícula '" + name + "'");
        }
    }

    private static Material block(String name, String owner) {
        Material material = Material.matchMaterial(name);
        if (material == null) {
            throw new IllegalArgumentException(owner + ": no existe el bloque '" + name + "'");
        }
        return material;
    }
}
