package com.sack.rpgroll.mobs.overhaul;

import java.util.List;

/** Reglas del bloque {@code overhaul:} de config.yml que no son leer un valor. */
public final class OverhaulConfig {

    /** Los que deciden si aparecen criaturas nuevas: cada uno lleva {@link #firstInstall} si falta. */
    public static final List<String> SWITCHES = List.of("overhaul.replace-vanilla", "overhaul.fauna.replace",
            "overhaul.originals", "overhaul.elites", "overhaul.bosses", "overhaul.ai");

    /** Los que empiezan apagados también en una instalación nueva: se escriben para que se vean. */
    public static final List<String> OFF_AT_FIRST = List.of("overhaul.difficulty");

    private OverhaulConfig() {
    }

    /**
     * Valor de cada uno de {@link #SWITCHES}: el escrito si lo hay; si no,
     * {@code true} en una instalación nueva y {@code false} al actualizar
     * (config.yml ya existía), para no cambiar de golpe un servidor en marcha.
     */
    public static boolean firstInstall(boolean configExisted, Boolean explicitValue) {
        return explicitValue != null ? explicitValue : !configExisted;
    }

}
