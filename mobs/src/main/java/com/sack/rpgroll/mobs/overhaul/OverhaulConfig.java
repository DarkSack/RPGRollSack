package com.sack.rpgroll.mobs.overhaul;

/** Reglas del bloque {@code overhaul:} de config.yml que no son leer un valor. */
public final class OverhaulConfig {

    private OverhaulConfig() {
    }

    /**
     * Valor de {@code overhaul.replace-vanilla}: el escrito si lo hay; si no,
     * {@code true} en una instalación nueva y {@code false} al actualizar
     * (config.yml ya existía), para no cambiar de golpe un servidor en marcha.
     */
    public static boolean firstInstall(boolean configExisted, Boolean explicitValue) {
        return explicitValue != null ? explicitValue : !configExisted;
    }

}
