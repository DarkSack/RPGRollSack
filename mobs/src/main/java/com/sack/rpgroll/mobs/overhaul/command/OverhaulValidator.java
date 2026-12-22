package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.elite.EliteDefinition;
import com.sack.rpgroll.mobs.overhaul.elite.EliteCombat;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultySettings;
import com.sack.rpgroll.mobs.overhaul.behavior.Goals;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorDefinition;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitDefinition;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.StatPlan;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.entity.EntityType;
import org.bukkit.World;
import org.bukkit.Material;
import org.bukkit.Particle;

import java.util.stream.Stream;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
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
            Set<String> lootIds, Set<String> actionTypes, Set<String> traitIds, VanillaEntityCatalog catalog,
            Collection<String> serverTypes) {
        return validate(variants, behaviorIds, lootIds, actionTypes, traitIds, catalog, serverTypes,
                PerformanceSettings.DEFAULTS.maxExplosionRadius());
    }

    public static List<String> validate(Collection<VariantDefinition> variants, Set<String> behaviorIds,
            Set<String> lootIds, Set<String> actionTypes, Set<String> traitIds, VanillaEntityCatalog catalog,
            Collection<String> serverTypes, double maxExplosionRadius) {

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

            List<String> unknown = v.traits().stream()
                    .filter(t -> !traitIds.contains(t.trim().toLowerCase(Locale.ROOT))).toList();
            if (!unknown.isEmpty()) {
                problems.add(at + "rasgos desconocidos " + unknown + " (no están en traits/)");
            }

            Double radius = v.stats().get("explosion_radius");
            if (radius != null && radius > maxExplosionRadius) {
                problems.add(at + "explosion_radius " + radius + " se recorta a " + maxExplosionRadius
                        + " (max-explosion-radius de performance.yml)");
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
     * etiqueta), estadísticas, bloques cercanos y partícula de respaldo. Un nombre mal
     * escrito no falla al cargar, solo hace que la variante no salga nunca.
     */
    public static List<String> validateReferences(Collection<VariantDefinition> variants,
            Predicate<String> biomeExists, Predicate<String> attributeExists) {

        List<String> problems = new ArrayList<>();

        for (VariantDefinition v : variants) {

            String at = "variante " + v.id() + ": ";

            for (String biome : v.conditions().biomes()) {
                if (!biomeExists.test(biome)) {
                    problems.add(at + "el bioma '" + biome + "' no existe en este servidor");
                }
            }
            StatPlan.attributes(v).forEach((stat, attribute) -> {
                if (!attributeExists.test(attribute)) {
                    problems.add(at + "la estadística '" + stat + "' no existe");
                }
            });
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

    /** Originales que no saldrían nunca, o que piden algo que no hacen. {@code usedByRules}: las variantes de spawn-rules/. */
    public static List<String> validateOriginals(Collection<VariantDefinition> variants, Set<String> usedByRules) {
        List<String> problems = new ArrayList<>();
        for (VariantDefinition v : variants) {
            String at = "variante " + v.id() + ": ";
            if (!v.original()) {
                if (!v.rules().removeGoals().isEmpty()) {
                    problems.add(at + "'remove-goals' solo vale en una original");
                }
                if (!v.rules().lastGoals().isEmpty()) {
                    problems.add(at + "'last-goals' solo vale en una original");
                }
                continue;
            }
            v.rules().removeGoals().stream().filter(goal -> !Goals.known().contains(goal))
                    .forEach(goal -> problems.add(at + "remove-goals: no existe '" + goal + "'"));
            v.rules().lastGoals().stream().filter(goal -> !Goals.known().contains(goal))
                    .forEach(goal -> problems.add(at + "last-goals: no existe '" + goal + "'"));
            if (v.model().modelEngineId() == null) {
                problems.add(at + "es original y no tiene 'model.id': no aparecerá");
            }
            if (v.spawn().replacementChance() > 0) {
                problems.add(at + "es original y no sustituye a nadie: 'replacement_chance' no hace nada");
            }
            if (!usedByRules.contains(v.id())) {
                problems.add(at + "es original y ninguna regla de spawn-rules/ la usa: no saldrá sola");
            }
        }
        return problems;
    }

    /** Vida y armadura de un zombi galáctico, el más duro de los corrientes. */
    private static final double GALACTIC_HEALTH = 80;
    private static final double GALACTIC_ARMOR = 2;

    /** {@code elites/} y su {@code _rules.yml}. {@code tierIds}: las rarezas de config.yml. */
    public static List<String> validateElites(Collection<EliteDefinition> elites, EliteRules rules,
            Set<String> tierIds, Collection<BehaviorDefinition> behaviors, Set<String> traitIds, Set<String> lootIds,
            Predicate<String> attributeExists) {

        List<String> problems = new ArrayList<>();
        Map<String, BehaviorDefinition> abilities = behaviors.stream()
                .collect(Collectors.toMap(BehaviorDefinition::id, Function.identity()));

        for (EliteDefinition elite : elites) {
            String at = "élite " + elite.id() + ": ";
            Stream.concat(elite.add().keySet().stream(), elite.multipliers().keySet().stream()).distinct()
                    .filter(stat -> !attributeExists.test(StatPlan.attribute(stat)))
                    .forEach(stat -> problems.add(at + "la estadística '" + stat + "' no existe"));
            for (String ability : elite.behavior().abilities()) {
                BehaviorDefinition behavior = abilities.get(ability);
                if (behavior == null) {
                    problems.add(at + "la habilidad '" + ability + "' no existe en behaviors/");
                    continue;
                }
                behavior.skills().stream().map(MobSkill::trigger)
                        .filter(trigger -> trigger != null && !EliteCombat.TRIGGERS.contains(trigger))
                        .forEach(trigger -> problems.add(at + "'" + ability + "' usa " + trigger
                                + ", que una élite no lanza: solo " + EliteCombat.TRIGGERS.stream().sorted().toList()));
            }
            elite.behavior().traits().stream().filter(trait -> !traitIds.contains(trait.trim().toLowerCase(Locale.ROOT)))
                    .forEach(trait -> problems.add(at + "el rasgo '" + trait + "' no existe en traits/"));
            if (elite.particle() != null && !plainParticle(elite.particle())) {
                problems.add(at + "la partícula '" + elite.particle() + "' no existe o necesita datos: no se verá");
            }
            elite.excludeEntities().stream().filter(type -> !entityType(type))
                    .forEach(type -> problems.add(at + "exclude-entities: no existe '" + type + "'"));
            if (elite.seconds(GALACTIC_HEALTH, GALACTIC_ARMOR, rules.limits()) > rules.limits().maxSeconds()) {
                problems.add(at + "nunca saldrá en un zombi galáctico: aguantaría más de "
                        + rules.limits().maxSeconds() + " segundos (limits.max-seconds)");
            }
            elite.behavior().warnings().forEach(warning -> problems.add(at + warning));
        }

        String at = "elites/_rules.yml: ";
        rules.tiers().keySet().stream().filter(tier -> !tierIds.contains(tier))
                .forEach(tier -> problems.add(at + "la rareza '" + tier + "' no existe en config.yml"));
        Set<String> known = elites.stream().map(EliteDefinition::id).collect(Collectors.toSet());
        rules.forbidden().stream().flatMap(Set::stream).distinct().sorted().filter(id -> !known.contains(id))
                .forEach(id -> problems.add(at + "forbidden: el modificador '" + id + "' no existe"));
        if (!lootIds.contains(rules.lootTable())) {
            problems.add(at + "la tabla de botín '" + rules.lootTable() + "' no existe en loot-tables/");
        }
        return problems;
    }

    private static boolean entityType(String name) {
        try {
            EntityType.valueOf(name);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** {@code difficulty.yml}. {@code regionIds}: las de regions/. */
    public static List<String> validateDifficulty(DifficultySettings difficulty, Set<String> regionIds) {
        List<String> problems = new ArrayList<>();
        difficulty.regions().keySet().stream().filter(region -> !regionIds.contains(region))
                .forEach(region -> problems.add("difficulty.yml: la región '" + region + "' no existe en regions/"));
        Set<String> dimensions = Arrays.stream(World.Environment.values()).map(Enum::name).collect(Collectors.toSet());
        difficulty.dimensions().keySet().stream().filter(dimension -> !dimensions.contains(dimension))
                .forEach(dimension -> problems.add("difficulty.yml: la dimensión '" + dimension + "' no existe"));
        if (difficulty.min() > difficulty.max()) {
            problems.add("difficulty.yml: min " + difficulty.min() + " es mayor que max " + difficulty.max());
        }
        return problems;
    }

    /** Los de otro espacio de nombres son de un paquete de recursos y aquí no se pueden comprobar. */
    public static List<String> validateSounds(Collection<VariantDefinition> variants, Predicate<String> soundExists) {
        return variants.stream().filter(v -> v.rules().sounds() != null).flatMap(v -> v.rules().sounds().names()
                .filter(sound -> !sound.contains(":") || sound.startsWith("minecraft:"))
                .filter(sound -> !soundExists.test(sound))
                .map(sound -> "variante " + v.id() + ": el sonido '" + sound + "' no existe")).toList();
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

    /** Efectos, bloques y etiquetas de bloque ({@code #…}) que el servidor no conoce, en {@code traits/}. */
    public static List<String> validateTraits(Collection<TraitDefinition> traits, Predicate<String> effectExists,
            Predicate<String> tagExists) {
        List<String> problems = new ArrayList<>();
        for (TraitDefinition trait : traits) {
            String at = "rasgo " + trait.id() + ": ";
            for (String effect : trait.effects()) {
                if (!effectExists.test(effect)) {
                    problems.add(at + "el efecto '" + effect + "' no existe");
                }
            }
            if (trait.hide() != null) {
                problems.addAll(unknownBlocks(at, trait.hide().onBlocks(), tagExists));
            }
        }
        return problems;
    }

    /** Escondites que no funcionarían: bloques que no existen, sin disfraz, o quieta y sin forma de salir. */
    public static List<String> validateHides(Collection<VariantDefinition> variants,
            Function<VariantDefinition, HideSettings> hides, Predicate<String> tagExists,
            Predicate<String> blockExists) {
        List<String> problems = new ArrayList<>();
        for (VariantDefinition v : variants) {
            HideSettings hide = hides.apply(v);
            if (hide == null) {
                continue;
            }
            String at = "variante " + v.id() + ": ";
            // Los bloques que hereda ya los revisa validateTraits.
            if (v.rules().hide() != null && v.rules().hide().isSet("on-blocks")) {
                problems.addAll(unknownBlocks(at, hide.onBlocks(), tagExists));
            }
            if (hide.replace() != null) {
                problems.addAll(unknownBlocks(at, hide.replace().blocks(), tagExists));
                problems.addAll(unknownBlocks(at, hide.replace().toppedBy(), tagExists));
            }
            if (hide.still() && hide.reveal() == null) {
                problems.add(at + "se esconde quieta (still) y sin 'reveal' no saldría nunca");
            }
            hide.disguise().stream().filter(block -> !blockExists.test(block))
                    .forEach(block -> problems.add(at + "el bloque de su disfraz '" + block + "' no existe"));
            if ((!hide.disguise().isEmpty() || hide.replace() != null) && hide.reveal() == null) {
                problems.add(at + "'disguise' y 'replace' solo valen en una emboscada: falta 'reveal'");
            }
            if (hide.needsModel() && v.model().modelEngineId() == null) {
                problems.add(at + "no se esconderá: su escondite pide modelo (needs-model) y no tiene 'model.id'");
            }
        }
        return problems;
    }

    private static List<String> unknownBlocks(String at, List<String> blocks, Predicate<String> tagExists) {
        return blocks.stream().filter(block -> !block.equalsIgnoreCase(HideSettings.ANY))
                .filter(block -> block.startsWith("#") ? !tagExists.test(block) : Material.matchMaterial(block) == null)
                .map(block -> at + "el bloque '" + block + "' no existe").toList();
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
