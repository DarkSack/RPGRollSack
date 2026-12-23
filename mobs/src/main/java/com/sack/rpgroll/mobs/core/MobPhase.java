package com.sack.rpgroll.mobs.core;

import java.util.List;
import java.util.Map;

/**
 * Una fase de jefe: al cruzar {@code healthThresholdPercent} de vida hacia
 * abajo, el mob adopta los multiplicadores de stats, skills adicionales,
 * override de bossbar/diálogo y partícula de aura de esta fase.
 * {@code combo} (0-1) es la probabilidad de encadenar el {@code then} de cada ataque.
 */
public record MobPhase(
        String id,
        double healthThresholdPercent,
        Map<String, Double> statMultipliers,
        List<MobSkill> skills,
        String bossBarColor,
        String bossBarTitle,
        String dialogueLine,
        String particleEffect,
        Long attackEveryMillis,
        Map<String, Double> attackWeights,
        long invulnerableMillis,
        double combo,
        long comboRestMillis) {

    /** Lo que descansa entre los dos ataques de un encadenado. */
    public static final long DEFAULT_COMBO_REST = 600;

    /** Sin cambios en los ataques con aviso. */
    public MobPhase(String id, double healthThresholdPercent, Map<String, Double> statMultipliers,
            List<MobSkill> skills, String bossBarColor, String bossBarTitle, String dialogueLine,
            String particleEffect) {
        this(id, healthThresholdPercent, statMultipliers, skills, bossBarColor, bossBarTitle, dialogueLine,
                particleEffect, null, Map.of(), 0);
    }

    /** Sin encadenar ataques. */
    public MobPhase(String id, double healthThresholdPercent, Map<String, Double> statMultipliers,
            List<MobSkill> skills, String bossBarColor, String bossBarTitle, String dialogueLine,
            String particleEffect, Long attackEveryMillis, Map<String, Double> attackWeights, long invulnerableMillis) {
        this(id, healthThresholdPercent, statMultipliers, skills, bossBarColor, bossBarTitle, dialogueLine,
                particleEffect, attackEveryMillis, attackWeights, invulnerableMillis, 0, DEFAULT_COMBO_REST);
    }

    public MobPhase {
        statMultipliers = statMultipliers == null ? Map.of() : Map.copyOf(statMultipliers);
        skills = skills == null ? List.of() : List.copyOf(skills);
        attackWeights = attackWeights == null ? Map.of() : Map.copyOf(attackWeights);
    }

    /** Esta fase con los ataques y la invulnerabilidad de {@code other}: el editor los conserva sin editarlos. */
    public MobPhase withAttacksOf(MobPhase other) {
        return new MobPhase(id, healthThresholdPercent, statMultipliers, skills, bossBarColor, bossBarTitle,
                dialogueLine, particleEffect, other.attackEveryMillis, other.attackWeights, other.invulnerableMillis,
                other.combo, other.comboRestMillis);
    }

}
