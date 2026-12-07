package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Avoid;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Placement;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Terrain;

import java.util.List;

/** Ruinas naturales de prueba. */
public final class Naturals {

    private Naturals() {
    }

    /** La Cripta del diseño (§5.2). */
    public static NaturalDefinition crypt() {
        return new NaturalDefinition("forgotten_crypt", true, "&7Cripta olvidada", "forgotten_crypt",
                List.of("#minecraft:is_forest", "#minecraft:is_taiga", "minecraft:plains", "minecraft:meadow"),
                40, 16, 123, new Placement(PlacementType.SURFACE, 6, 0, 60), Terrain.BURY,
                new Avoid("minecraft:villages", 6),
                List.of(new GuardianSpec(null, "SKELETON", null, 3), new GuardianSpec(null, "ZOMBIE", null, 2)),
                "minecraft:chests/simple_dungeon", -1);
    }

    public static NaturalDefinition withSpacing(NaturalDefinition n, int spacing, int separation) {
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), spacing,
                separation, n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    public static NaturalDefinition withId(NaturalDefinition n, String id) {
        return new NaturalDefinition(id, n.enabled(), n.displayName(), id, n.biomes(), n.spacing(), n.separation(),
                n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(), n.respawnMillis());
    }

    public static NaturalDefinition withPlacement(NaturalDefinition n, Placement placement, Terrain terrain) {
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), placement, terrain, n.avoid(), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    public static NaturalDefinition withoutAvoid(NaturalDefinition n) {
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), null, n.guardians(), n.lootTable(),
                n.respawnMillis());
    }

    public static NaturalDefinition withGuardians(NaturalDefinition n, List<GuardianSpec> guardians) {
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), guardians, n.lootTable(),
                n.respawnMillis());
    }

    public static NaturalDefinition withRespawn(NaturalDefinition n, long respawnMillis) {
        return new NaturalDefinition(n.id(), n.enabled(), n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(),
                respawnMillis);
    }

    public static NaturalDefinition disabled(NaturalDefinition n) {
        return new NaturalDefinition(n.id(), false, n.displayName(), n.structureId(), n.biomes(), n.spacing(),
                n.separation(), n.salt(), n.placement(), n.terrain(), n.avoid(), n.guardians(), n.lootTable(),
                n.respawnMillis());
    }
}
