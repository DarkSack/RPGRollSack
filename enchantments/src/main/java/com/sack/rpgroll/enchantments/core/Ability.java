package com.sack.rpgroll.enchantments.core;

import java.util.List;
import java.util.Set;

/**
 * Una habilidad de un encantamiento: cuándo se dispara y qué hace. Un encantamiento lleva las que
 * quiera; la que se escribe en la raíz del YAML es la primera y las de {@code abilities} van detrás.
 * {@code chance} (en %) y {@code cooldown} (en segundos) son fórmulas y pueden usar el nivel.
 */
public record Ability(Set<Trigger> triggers, List<String> conditions, String chance, String cooldown,
                      List<EnchantEffect> effects) {

    public Ability {
        triggers = triggers == null ? Set.of() : Set.copyOf(triggers);
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
        chance = chance == null || chance.isBlank() ? "100" : chance;
        cooldown = cooldown == null || cooldown.isBlank() ? "0" : cooldown;
        effects = effects == null ? List.of() : List.copyOf(effects);
    }

}
