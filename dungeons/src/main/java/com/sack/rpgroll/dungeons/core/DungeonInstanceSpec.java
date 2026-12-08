package com.sack.rpgroll.dungeons.core;

import java.util.Locale;

/**
 * Lo que hace instanciada a una mazmorra: cada grupo juega en su parcela, construida desde una plantilla.
 *
 * @param mode            lo escrito en {@code mode:}; solo {@code instanced} vale, lo demás lo marca el validador
 * @param template        archivo {@code .nbt} en {@code instances/templates/}; el parser pone {@code <id>.nbt}
 * @param timeLimitMillis tope de la corrida; 0 = sin tope
 * @param maxInstances    corridas a la vez de esta mazmorra; 0 o menos = solo el tope global
 */
public record DungeonInstanceSpec(String mode, String template, long timeLimitMillis, int maxInstances) {

    public static final String INSTANCED = "instanced";

    public DungeonInstanceSpec {
        mode = mode == null ? INSTANCED : mode.trim().toLowerCase(Locale.ROOT);
        template = template == null ? "" : template.trim();
        timeLimitMillis = Math.max(0, timeLimitMillis);
        maxInstances = Math.max(0, maxInstances);
    }

    public boolean instanced() {
        return INSTANCED.equals(mode);
    }
}
