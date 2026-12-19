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
 */
public record VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
        Map<String, String> animations, boolean inherit, Set<Material> food) {

    public static final VariantRules NONE = new VariantRules(null, Set.of(), Set.of(), true, Map.of());

    public VariantRules {
        forbid = Set.copyOf(forbid);
        allow = Set.copyOf(allow);
        animations = Map.copyOf(animations);
        food = Set.copyOf(food);
    }

    public VariantRules(ConfigurationSection hide, Set<Forbid> forbid, Set<Forbid> allow, boolean hideEquipment,
            Map<String, String> animations) {
        this(hide, forbid, allow, hideEquipment, animations, true, Set.of());
    }

    /** Cómo se llama en este modelo la animación {@code id}. */
    public String animation(String id) {
        return animations.getOrDefault(id, id);
    }
}
