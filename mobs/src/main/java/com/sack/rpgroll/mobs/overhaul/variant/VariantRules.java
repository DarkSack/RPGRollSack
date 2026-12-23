package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;
import java.util.Set;

/**
 * Lo que la variante escribe encima de sus rasgos: {@code hide:} (solo las claves que cambia), {@code forbid:},
 * {@code allow:} y cómo se lleva con su modelo.
 *
 * @param hide          sección tal cual, o {@code null}
 * @param hideEquipment con el modelo puesto no se ven ni el arco ni la armadura de la criatura vanilla
 * @param animations    nombre en el modelo de las animaciones que pide el plugin
 * @param inherit       sus crías salen como ella (la mitad de las veces, si el otro padre es distinto)
 * @param food          con qué se cría en vez de la comida de siempre; vacía, la de siempre
 * @param babyScale     tamaño del modelo mientras es cría, sobre el del adulto
 * @param woolBones     huesos del modelo que toman el color de la lana de la oveja
 * @param removeGoals   objetivos de la IA de su base que no tiene, por su nombre de Paper; solo en las originales
 * @param lastGoals     los que solo sigue si no tiene otra cosa que hacer (pasear, por detrás de atacar)
 * @param sounds        los suyos en vez de los de su base, o {@code null}
 * @param aiProfile     su forma de pelear, de {@code ai/}; {@code null}, la de su tipo
 * @param original      criatura propia: no sustituye a la vanilla que le pone la IA
 */
public record VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
        Map<String, String> animations, boolean inherit, Set<Material> food, double babyScale,
        Set<String> woolBones, boolean original, Set<String> removeGoals, Set<String> lastGoals,
        VariantSounds sounds, String aiProfile) {

    /** Como las crías vanilla. */
    static final double BABY_SCALE = 0.5;

    public static final VariantRules NONE = new VariantRules(null, Set.of(), Set.of(), true, Map.of());

    public VariantRules {
        forbid = Set.copyOf(forbid);
        allow = Set.copyOf(allow);
        animations = Map.copyOf(animations);
        food = Set.copyOf(food);
        woolBones = Set.copyOf(woolBones);
        removeGoals = Set.copyOf(removeGoals);
        lastGoals = Set.copyOf(lastGoals);
    }

    public VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
            Map<String, String> animations) {
        this(hide, forbid, allow, hideEquipment, animations, true, Set.of(), BABY_SCALE, Set.of());
    }

    public VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
            Map<String, String> animations, boolean inherit, Set<Material> food, double babyScale,
            Set<String> woolBones) {
        this(hide, forbid, allow, hideEquipment, animations, inherit, food, babyScale, woolBones, false, Set.of(),
                Set.of(), null, null);
    }

    /** Cómo se llama en este modelo la animación {@code id}. */
    public String animation(String id) {
        return animations.getOrDefault(id, id);
    }
}
