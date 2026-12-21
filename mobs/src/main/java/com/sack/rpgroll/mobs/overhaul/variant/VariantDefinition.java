package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobWeakness;

import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.List;
import java.util.Map;

/**
 * Una variante de una criatura vanilla ({@code variants/**.yml}). Se aplica
 * sobre la misma entidad: PDC, modificadores de atributo y habilidades por
 * eventos. Sin nombre visible: {@code displayName} sale en la barra de vida
 * y en el bestiario. {@code stats} son valores absolutos (vida 24);
 * {@code multipliers} se multiplican ({@code movement_multiplier: 1.05} en el YAML).
 * {@code warnings} = avisos del lector para el validador.
 */
public record VariantDefinition(
        String id,
        String entityType,
        String family,
        String displayName,
        VariantConditions conditions,
        VariantSpawn spawn,
        Map<String, Double> stats,
        Map<String, Double> multipliers,
        List<String> abilities,
        List<MobSkill> skills,
        List<String> traits,
        String lootTable,
        boolean replaceVanillaLoot,
        MobModel model,
        String fallbackParticle,
        Map<String, Double> resistances,
        List<MobWeakness> weaknesses,
        boolean inheritOnTransform,
        String bestiaryRarity,
        List<String> warnings,
        VariantRules rules) implements RPGContent {

    public VariantDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("variante sin 'id'");
        }
        conditions = conditions == null ? VariantConditions.none() : conditions;
        spawn = spawn == null ? new VariantSpawn(0, null, 1, null) : spawn;
        stats = stats == null ? Map.of() : Map.copyOf(stats);
        multipliers = multipliers == null ? Map.of() : Map.copyOf(multipliers);
        abilities = abilities == null ? List.of() : List.copyOf(abilities);
        skills = skills == null ? List.of() : List.copyOf(skills);
        traits = traits == null ? List.of() : List.copyOf(traits);
        displayName = displayName == null || displayName.isBlank() ? id : displayName;
        family = family == null || family.isBlank() ? entityType.toLowerCase(java.util.Locale.ROOT) : family;
        model = model == null ? MobModel.defaults(entityType) : model;
        resistances = resistances == null ? Map.of() : Map.copyOf(resistances);
        weaknesses = weaknesses == null ? List.of() : List.copyOf(weaknesses);
        bestiaryRarity = bestiaryRarity == null ? "common" : bestiaryRarity;
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
        rules = rules == null ? VariantRules.NONE : rules;
    }

    public VariantDefinition(String id, String entityType, String family, String displayName,
            VariantConditions conditions, VariantSpawn spawn, Map<String, Double> stats,
            Map<String, Double> multipliers, List<String> abilities, List<MobSkill> skills, List<String> traits,
            String lootTable, boolean replaceVanillaLoot, MobModel model, String fallbackParticle,
            Map<String, Double> resistances, List<MobWeakness> weaknesses, boolean inheritOnTransform,
            String bestiaryRarity, List<String> warnings) {
        this(id, entityType, family, displayName, conditions, spawn, stats, multipliers, abilities, skills, traits,
                lootTable, replaceVanillaLoot, model, fallbackParticle, resistances, weaknesses, inheritOnTransform,
                bestiaryRarity, warnings, VariantRules.NONE);
    }

    /** Criatura propia, que no sustituye a ninguna. */
    public boolean original() {
        return rules.original();
    }

    public VariantGroup group() {
        return original() ? VariantGroup.ORIGINAL : fauna(entityType) ? VariantGroup.FAUNA : VariantGroup.HOSTILE;
    }

    /** De un animal u otra criatura pacífica: la gobierna {@code overhaul.fauna} y gasta sus propios topes. */
    public boolean fauna() {
        return group() == VariantGroup.FAUNA;
    }

    /** Todo lo vivo que el juego no cuenta como enemigo; un tipo desconocido, no. */
    public static boolean fauna(String entityType) {
        try {
            Class<? extends Entity> kind = EntityType.valueOf(entityType).getEntityClass();
            return kind != null && LivingEntity.class.isAssignableFrom(kind) && !Enemy.class.isAssignableFrom(kind);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** {@code block_damage: 0}: su explosión no rompe bloques. */
    public boolean breaksNoBlocks() {
        Double blockDamage = stats.get("block_damage");
        return blockDamage != null && blockDamage <= 0;
    }

}
