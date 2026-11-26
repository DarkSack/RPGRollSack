package com.sack.rpgroll.structures.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;
import java.util.function.Consumer;

/** Ajustes de {@code config.yml}. */
public record StructuresSettings(String language, String menusPack, BreakPolicy breakPolicy) {

    /** Qué pasa al romper una mesa con una obra activa. */
    public enum BreakPolicy { BLOCK, PAUSE, CANCEL }

    public static StructuresSettings from(ConfigurationSection root, Consumer<String> warn) {
        String language = root.getString("language", "es");
        String pack = root.getString("menus.pack", "");
        String raw = root.getString("break-policy", "block");
        BreakPolicy policy = BreakPolicy.BLOCK;
        if (!raw.isBlank()) {
            try {
                policy = BreakPolicy.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                warn.accept("break-policy: '" + raw + "' no es block, pause ni cancel; uso block.");
            }
        }
        return new StructuresSettings(language, pack, policy);
    }

    /** Pack de los fondos del jar (resourcepack/, namespace rpgroll_structures). */
    public static final String JAR_MENUS = "rpgroll_structures:menus";

    /**
     * {@code menus.pack} ya resuelto: {@code auto} es el pack del jar si se registró en SackResourcePack y, si no,
     * vacío (cofres normales: sin el pack el jugador vería «▯» y botones invisibles). Otro valor se usa tal cual.
     */
    public static String menusPack(String configured, boolean embeddedPackRegistered) {
        String v = configured == null ? "" : configured.trim();
        if (v.equalsIgnoreCase("auto")) {
            return embeddedPackRegistered ? JAR_MENUS : "";
        }
        return v;
    }
}
