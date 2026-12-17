package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.mobs.core.MobSkill;

import java.util.List;

/**
 * Habilidad reutilizable de {@code behaviors/*.yml}: una o más
 * {@link MobSkill} con la sintaxis de siempre. Las variantes la citan por
 * id en {@code abilities}.
 */
public record BehaviorDefinition(String id, List<MobSkill> skills) implements RPGContent {

    public BehaviorDefinition {
        skills = skills == null ? List.of() : List.copyOf(skills);
    }

}
