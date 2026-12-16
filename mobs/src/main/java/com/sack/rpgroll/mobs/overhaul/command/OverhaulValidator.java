package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorDefinition;
import com.sack.rpgroll.mobs.overhaul.behavior.Traits;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Material;
import org.bukkit.Particle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Revisión de todo el contenido del overhaul para {@code /mobadmin overhaul
 * validate}: referencias rotas, tipos que no admiten variantes, acciones y
 * rasgos desconocidos, porcentajes mal escritos y tipos del servidor sin
 * clasificar. Un mensaje en español por problema; lista vacía = todo bien.
 */
public final class OverhaulValidator {

    private OverhaulValidator() {
    }

    public static List<String> validate(Collection<VariantDefinition> variants, Set<String> behaviorIds,
            Set<String> lootIds, Set<String> actionTypes, VanillaEntityCatalog catalog,
            Collection<String> serverTypes) {

        List<String> problems = new ArrayList<>();

        for (VariantDefinition v : variants) {

            String at = "variante " + v.id() + ": ";

            EntitySupport support = catalog.support(v.entityType());
            if (support == EntitySupport.EXCLUDED) {
                problems.add(at + "el tipo " + v.entityType() + " no admite variantes (" + catalog.reason(v.entityType())
                        + ")");
            } else if (support == EntitySupport.COSMETIC && !(v.stats().isEmpty() && v.multipliers().isEmpty())) {
                problems.add(at + "el tipo " + v.entityType() + " es solo cosmético: sus stats se ignoran");
            }

            for (String ability : v.abilities()) {
                if (!behaviorIds.contains(ability)) {
                    problems.add(at + "la habilidad '" + ability + "' no existe en behaviors/");
                }
            }

            if (v.lootTable() != null && !lootIds.contains(v.lootTable())) {
                problems.add(at + "la tabla de botín '" + v.lootTable() + "' no existe en loot-tables/");
            }

            problems.addAll(skillProblems(at, v.skills(), actionTypes));

            int known = Traits.parse(v.traits()).size();
            if (known != v.traits().size()) {
                List<String> unknown = v.traits().stream()
                        .filter(t -> Traits.parse(List.of(t)).isEmpty()).toList();
                problems.add(at + "rasgos desconocidos " + unknown);
            }

            Double radius = v.stats().get("explosion_radius");
            if (radius != null && radius > 1) {
                problems.add(at + "explosion_radius " + radius + " se recorta a 1 (nunca más que vanilla)");
            }

            for (String warning : v.warnings()) {
                problems.add(at + warning);
            }
        }

        for (String type : catalog.unclassified(serverTypes)) {
            problems.add("tipo sin clasificar en vanilla-entities.yml: " + type + " (queda excluded)");
        }

        return problems;
    }

    /**
     * Nombres que el servidor no conoce: biomas (con {@code #} si son
     * etiqueta), bloques cercanos y partícula de respaldo. Un nombre mal
     * escrito no falla al cargar, solo hace que la variante no salga nunca.
     */
    public static List<String> validateReferences(Collection<VariantDefinition> variants,
            Predicate<String> biomeExists) {

        List<String> problems = new ArrayList<>();

        for (VariantDefinition v : variants) {

            String at = "variante " + v.id() + ": ";

            for (String biome : v.conditions().biomes()) {
                if (!biomeExists.test(biome)) {
                    problems.add(at + "el bioma '" + biome + "' no existe en este servidor");
                }
            }
            for (String block : v.conditions().nearbyBlocks()) {
                if (Material.matchMaterial(block) == null) {
                    problems.add(at + "el bloque cercano '" + block + "' no existe");
                }
            }
            if (v.fallbackParticle() != null && !plainParticle(v.fallbackParticle())) {
                problems.add(at + "la partícula de respaldo '" + v.fallbackParticle()
                        + "' no existe o necesita datos: no se verá");
            }
        }

        return problems;
    }

    private static boolean plainParticle(String name) {
        try {
            return Particle.valueOf(name.trim().toUpperCase(Locale.ROOT)).getDataType() == Void.class;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Acciones desconocidas o disparadores inválidos en los comportamientos de {@code behaviors/}. */
    public static List<String> validateBehaviors(Collection<BehaviorDefinition> behaviors, Set<String> actionTypes) {
        List<String> problems = new ArrayList<>();
        for (BehaviorDefinition behavior : behaviors) {
            problems.addAll(skillProblems("comportamiento " + behavior.id() + ": ", behavior.skills(), actionTypes));
        }
        return problems;
    }

    private static List<String> skillProblems(String at, List<MobSkill> skills, Set<String> actionTypes) {

        List<String> problems = new ArrayList<>();

        for (MobSkill skill : skills) {
            if (skill.trigger() == null) {
                problems.add(at + "la habilidad '" + skill.id() + "' no tiene un trigger válido");
            }
            for (MobAction action : skill.actions()) {
                if (!actionTypes.contains(action.type())) {
                    problems.add(at + "acción desconocida " + action.type() + " en '" + skill.id() + "'");
                }
            }
        }

        return problems;
    }

}
