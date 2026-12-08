package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.dungeons.core.DungeonValidator.Problem;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Avoid;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Placement;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Terrain;
import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureSourceType;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalValidatorTest {

    private static StructureDefinition structure(String id, StructureSourceType type, int width, int depth) {
        return new StructureDefinition(id, id, "", null, type, width, 5, depth, 0, 0, 0,
                Map.of('#', "minecraft:stone", 'x', "minecraft:oak_stairs[facing=east]"), List.of());
    }

    /** Todo existe salvo lo que diga cada prueba. */
    private static final class Fixture {
        StructureDefinition crypt = structure("forgotten_crypt", StructureSourceType.CUSTOM, 21, 21);
        Predicate<String> nbt = s -> true;
        Predicate<String> biome = b -> true;
        Predicate<String> state = s -> true;
        Predicate<String> mob = m -> true;
        Predicate<String> entity = e -> true;
        Predicate<String> loot = l -> true;

        NaturalValidator validator() {
            return new NaturalValidator(id -> Optional.ofNullable(id.equals(crypt.id()) ? crypt : null), nbt, biome,
                    state, mob, entity, loot, d -> new int[] { d.width(), d.height(), d.depth() });
        }

        List<Problem> validate(NaturalDefinition n) {
            return validator().validate(n);
        }
    }

    private static Problem only(List<Problem> problems) {
        assertEquals(1, problems.size(), problems.toString());
        return problems.getFirst();
    }

    private static void assertProblem(List<Problem> problems, String key, boolean blocking, Object... args) {
        Problem p = only(problems);
        assertEquals(key, p.key());
        assertEquals(blocking, p.blocking());
        assertEquals(List.of(args), List.of(p.args()));
    }

    private static NaturalDefinition withStructure(String structureId) {
        NaturalDefinition n = Naturals.crypt();
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), structureId, n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    private static NaturalDefinition withBiomes(List<String> biomes) {
        NaturalDefinition n = Naturals.crypt();
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), biomes, n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    private static NaturalDefinition withLoot(String table) {
        NaturalDefinition n = Naturals.crypt();
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), table,
                n.respawnMillis());
    }

    private static NaturalDefinition withAvoid(String set) {
        NaturalDefinition n = Naturals.crypt();
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), new Avoid(set, 4), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    @Test
    void cleanNaturalHasNoProblems() {
        Fixture f = new Fixture();

        assertEquals(List.of(), f.validate(Naturals.crypt()));
        assertTrue(f.validator().writable(Naturals.crypt()));
    }

    @Test
    void structureMissing() {
        assertProblem(new Fixture().validate(withStructure("nada")), "natural-structure-missing", true,
                "structure", "nada");
    }

    @Test
    void schematicIsBlocking() {
        Fixture f = new Fixture();
        f.crypt = structure("forgotten_crypt", StructureSourceType.SCHEMATIC, 21, 21);

        assertProblem(f.validate(Naturals.crypt()), "natural-schematic", true);
    }

    @Test
    void nativeWithoutNbt() {
        Fixture f = new Fixture();
        f.crypt = structure("forgotten_crypt", StructureSourceType.NATIVE, 21, 21);
        f.nbt = s -> false;

        assertProblem(f.validate(Naturals.crypt()), "natural-nbt-missing", true, "structure", "forgotten_crypt");
    }

    @Test
    void badBlockState() {
        Fixture f = new Fixture();
        f.state = s -> !s.contains("stairs");

        assertProblem(f.validate(Naturals.crypt()), "natural-bad-state", true,
                "state", "minecraft:oak_stairs[facing=east]");
    }

    @Test
    void spacingNotAboveSeparation() {
        assertProblem(new Fixture().validate(Naturals.withSpacing(Naturals.crypt(), 16, 16)), "natural-spacing", true,
                "spacing", 16, "separation", 16);
    }

    @Test
    void minAboveMaxHeight() {
        NaturalDefinition n = Naturals.withPlacement(Naturals.crypt(),
                new Placement(PlacementType.FIXED_HEIGHT, 0, 70, 20), Terrain.BURY);

        assertProblem(new Fixture().validate(n), "natural-height", true, "min", 70, "max", 20);
    }

    @Test
    void noBiomesWarns() {
        assertProblem(new Fixture().validate(withBiomes(List.of())), "natural-no-biomes", false);
    }

    @Test
    void unknownBiomeWarns() {
        Fixture f = new Fixture();
        f.biome = b -> !b.equals("minecraft:jungla");

        assertProblem(f.validate(withBiomes(List.of("minecraft:plains", "minecraft:jungla"))),
                "natural-unknown-biome", false, "biome", "minecraft:jungla");
    }

    @Test
    void malformedBiomeBlocks() {
        assertProblem(new Fixture().validate(withBiomes(List.of("Bosque Oscuro"))), "natural-bad-biome", true,
                "biome", "Bosque Oscuro");
    }

    @Test
    void unknownMobWithoutFallbackWarns() {
        Fixture f = new Fixture();
        f.mob = m -> false;
        NaturalDefinition n = Naturals.withGuardians(Naturals.crypt(), List.of(new GuardianSpec("lich", null, null, 1)));

        assertProblem(f.validate(n), "natural-unknown-mob", false, "mob", "lich");
    }

    @Test
    void fallbackCoversUnknownMob() {
        Fixture f = new Fixture();
        f.mob = m -> false;
        NaturalDefinition n = Naturals.withGuardians(Naturals.crypt(),
                List.of(new GuardianSpec("lich", null, "SKELETON", 1)));

        assertEquals(List.of(), f.validate(n));
    }

    @Test
    void unknownEntityWarns() {
        Fixture f = new Fixture();
        f.entity = e -> !e.equals("DRAGON_RAT");
        NaturalDefinition n = Naturals.withGuardians(Naturals.crypt(),
                List.of(new GuardianSpec(null, "DRAGON_RAT", null, 1)));

        assertProblem(f.validate(n), "natural-unknown-entity", false, "entity", "DRAGON_RAT");
    }

    @Test
    void unknownFallbackWarns() {
        Fixture f = new Fixture();
        f.entity = e -> false;
        f.mob = m -> false;
        NaturalDefinition n = Naturals.withGuardians(Naturals.crypt(),
                List.of(new GuardianSpec("lich", null, "NADA", 1)));

        assertProblem(f.validate(n), "natural-unknown-entity", false, "entity", "NADA");
    }

    @Test
    void unknownLootWarns() {
        Fixture f = new Fixture();
        f.loot = l -> false;

        assertProblem(f.validate(withLoot("minecraft:chests/nada")), "natural-unknown-loot", false,
                "table", "minecraft:chests/nada");
    }

    @Test
    void tooBigWarns() {
        Fixture f = new Fixture();
        f.crypt = structure("forgotten_crypt", StructureSourceType.CUSTOM, 65, 10);

        assertProblem(f.validate(Naturals.crypt()), "natural-too-big", false, "size", "65x5x10");
    }

    @Test
    void badIdBlocks() {
        NaturalDefinition n = Naturals.withId(Naturals.crypt(), "Cripta Olvidada");
        Fixture f = new Fixture();
        f.crypt = structure("Cripta Olvidada", StructureSourceType.CUSTOM, 21, 21);

        assertProblem(f.validate(n), "natural-bad-id", true, "id", "Cripta Olvidada");
    }

    @Test
    void unknownAvoidSetBlocks() {
        assertProblem(new Fixture().validate(withAvoid("minecraft:village")), "natural-bad-avoid", true,
                "set", "minecraft:village");
        assertEquals(List.of(), new Fixture().validate(withAvoid("minecraft:trial_chambers")));
    }

    @Test
    void writableFalseWithBlocking() {
        Fixture f = new Fixture();
        f.state = s -> false;

        assertFalse(f.validator().writable(Naturals.crypt()));
        assertTrue(f.validate(Naturals.crypt()).stream().allMatch(Problem::blocking));
        assertEquals(Set.of("natural-bad-state"),
                Set.copyOf(f.validate(Naturals.crypt()).stream().map(Problem::key).toList()));
    }
}
