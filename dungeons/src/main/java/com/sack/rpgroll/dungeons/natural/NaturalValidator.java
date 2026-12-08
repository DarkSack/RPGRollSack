package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.dungeons.core.DungeonValidator.Problem;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackContent;
import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureSourceType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Busca en una ruina natural lo que rompería el datapack (bloqueante: no se escribe) o lo que solo la deja coja
 * (aviso). Lo que consulta al servidor se inyecta, así que se prueba sin servidor.
 */
public final class NaturalValidator {

    /** Ancho o largo a partir del cual Minecraft puede cortar la pieza al generarla. */
    static final int MAX_SIDE = 64;

    /** Un bioma o etiqueta que el datapack puede escribir sin que Minecraft rechace el archivo entero. */
    private static final Pattern BIOME = Pattern.compile("#?([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    /**
     * Conjuntos de estructuras vanilla de 26.1. Un {@code other_set} que no existe impide cargar el datapack, y el
     * registro no se puede consultar antes de escribirlo.
     */
    static final Set<String> VANILLA_SETS = Set.of("ancient_cities", "buried_treasures", "desert_pyramids",
            "end_cities", "igloos", "jungle_temples", "mineshafts", "nether_complexes", "nether_fossils",
            "ocean_monuments", "ocean_ruins", "pillager_outposts", "ruined_portals", "shipwrecks", "strongholds",
            "swamp_huts", "trail_ruins", "trial_chambers", "villages", "woodland_mansions");

    private final Function<String, Optional<StructureDefinition>> structures;
    private final Predicate<String> nbtExists;
    private final Predicate<String> biomeOrTagExists;
    private final Predicate<String> blockStateValid;
    private final Predicate<String> mobExists;
    private final Predicate<String> entityTypeExists;
    private final Predicate<String> lootTableExists;
    private final Function<StructureDefinition, int[]> size;

    public NaturalValidator(Function<String, Optional<StructureDefinition>> structures, Predicate<String> nbtExists,
            Predicate<String> biomeOrTagExists, Predicate<String> blockStateValid, Predicate<String> mobExists,
            Predicate<String> entityTypeExists, Predicate<String> lootTableExists,
            Function<StructureDefinition, int[]> size /* [ancho, alto, largo] */) {
        this.structures = structures;
        this.nbtExists = nbtExists;
        this.biomeOrTagExists = biomeOrTagExists;
        this.blockStateValid = blockStateValid;
        this.mobExists = mobExists;
        this.entityTypeExists = entityTypeExists;
        this.lootTableExists = lootTableExists;
        this.size = size;
    }

    /** Sin problemas bloqueantes: puede llegar al datapack. */
    public boolean writable(NaturalDefinition n) {
        return validate(n).stream().noneMatch(Problem::blocking);
    }

    public List<Problem> validate(NaturalDefinition n) {
        List<Problem> problems = new ArrayList<>();

        if (!DatapackContent.SAFE_ID.matcher(n.id()).matches()) {
            problems.add(new Problem(true, "natural-bad-id", "id", n.id()));
        }
        validateStructure(n, problems);
        if (n.spacing() <= n.separation()) {
            problems.add(new Problem(true, "natural-spacing", "spacing", n.spacing(), "separation", n.separation()));
        }
        if (n.placement().type() == PlacementType.FIXED_HEIGHT && n.placement().minY() > n.placement().maxY()) {
            problems.add(new Problem(true, "natural-height", "min", n.placement().minY(), "max",
                    n.placement().maxY()));
        }
        if (n.avoid() != null && !knownSet(n.avoid().structureSet())) {
            problems.add(new Problem(true, "natural-bad-avoid", "set", n.avoid().structureSet()));
        }

        if (n.biomes().isEmpty()) {
            problems.add(new Problem(false, "natural-no-biomes"));
        }
        for (String biome : n.biomes()) {
            if (!BIOME.matcher(biome).matches()) {
                problems.add(new Problem(true, "natural-bad-biome", "biome", biome));
            } else if (!biomeOrTagExists.test(biome)) {
                problems.add(new Problem(false, "natural-unknown-biome", "biome", biome));
            }
        }

        for (GuardianSpec guardian : n.guardians()) {
            if (guardian.mobId() != null && !mobExists.test(guardian.mobId()) && guardian.fallback() == null) {
                problems.add(new Problem(false, "natural-unknown-mob", "mob", guardian.mobId()));
            }
            for (String entity : new String[] { guardian.entity(), guardian.fallback() }) {
                if (entity != null && !entityTypeExists.test(entity)) {
                    problems.add(new Problem(false, "natural-unknown-entity", "entity", entity));
                }
            }
        }

        if (n.lootTable() != null && !lootTableExists.test(n.lootTable())) {
            problems.add(new Problem(false, "natural-unknown-loot", "table", n.lootTable()));
        }
        return problems;
    }

    private void validateStructure(NaturalDefinition n, List<Problem> problems) {
        Optional<StructureDefinition> found = structures.apply(n.structureId());
        if (found.isEmpty()) {
            problems.add(new Problem(true, "natural-structure-missing", "structure", n.structureId()));
            return;
        }
        StructureDefinition structure = found.get();
        if (structure.sourceType() == StructureSourceType.SCHEMATIC) {
            problems.add(new Problem(true, "natural-schematic"));
            return;
        }
        if (structure.sourceType() == StructureSourceType.NATIVE && !nbtExists.test(structure.id())) {
            problems.add(new Problem(true, "natural-nbt-missing", "structure", structure.id()));
            return;
        }
        if (structure.sourceType() == StructureSourceType.CUSTOM) {
            for (String state : new LinkedHashSet<>(structure.palette().values())) {
                if (!blockStateValid.test(state)) {
                    problems.add(new Problem(true, "natural-bad-state", "state", state));
                }
            }
        }
        int[] dims = size.apply(structure);
        if (dims != null && (dims[0] > MAX_SIDE || dims[2] > MAX_SIDE)) {
            problems.add(new Problem(false, "natural-too-big", "size", dims[0] + "x" + dims[1] + "x" + dims[2]));
        }
    }

    private static boolean knownSet(String set) {
        String name = set.startsWith("minecraft:") ? set.substring("minecraft:".length()) : set;
        return VANILLA_SETS.contains(name);
    }
}
