package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bloque {@code overhaul.fauna} de config.yml: qué pueden cambiar las variantes de un animal vanilla
 * ({@link VariantDefinition#fauna()}). Lo apagado se quita de la definición al cargarla, así el resto del
 * motor no tiene que preguntar.
 *
 * @param replace los animales que aparecen pueden salir como variante
 * @param stats   vida, velocidad, daño y resistencias
 * @param skills  habilidades, rasgos y camuflaje
 * @param food    comida de cría propia
 */
public record FaunaSettings(boolean replace, boolean stats, boolean skills, boolean food) {

    public static final FaunaSettings OFF = new FaunaSettings(false, false, false, false);

    public static FaunaSettings from(ConfigurationSection section) {
        return section == null ? OFF : new FaunaSettings(section.getBoolean("replace"), section.getBoolean("stats"),
                section.getBoolean("skills"), section.getBoolean("food"));
    }

    /** La variante con solo lo encendido; la misma si no es de un animal. */
    public VariantDefinition apply(VariantDefinition v) {

        if (!v.fauna()) {
            return v;
        }

        VariantRules r = v.rules();
        VariantRules rules = new VariantRules(skills ? r.hide() : null, r.forbid(), r.allow(), r.hideEquipment(),
                r.animations(), r.inherit(), food ? r.food() : Set.of(), r.babyScale(),
                r.woolBones(), false, r.removeGoals(), r.lastGoals(), r.sounds(), r.aiProfile());

        return new VariantDefinition(v.id(), v.entityType(), v.family(), v.displayName(), v.conditions(), v.spawn(),
                stats ? v.stats() : Map.of(), stats ? v.multipliers() : Map.of(),
                skills ? v.abilities() : List.of(), skills ? v.skills() : List.of(), skills ? v.traits() : List.of(),
                v.lootTable(), v.replaceVanillaLoot(), v.model(), v.fallbackParticle(),
                stats ? v.resistances() : Map.of(), stats ? v.weaknesses() : List.of(), v.inheritOnTransform(),
                v.bestiaryRarity(), v.warnings(), rules);
    }
}
