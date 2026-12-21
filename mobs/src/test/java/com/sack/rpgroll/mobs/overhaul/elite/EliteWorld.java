package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitEngine;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.util.BoundingBox;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Las piezas de las élites montadas sobre criaturas de mentira. */
class EliteWorld implements AutoCloseable {

    final World world = mock(World.class);
    final Map<String, EliteDefinition> files = new HashMap<>();
    final EliteManager elites = mock(EliteManager.class);
    final TraitEngine traits = mock(TraitEngine.class);
    final VariantRuntime variants = mock(VariantRuntime.class);
    final SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
    final EliteApplier applier = new EliteApplier(traits, variants);
    final EliteRuntime runtime = new EliteRuntime(elites, applier, caps, () -> this.enabled);
    boolean enabled = true;
    private final MockedStatic<VariantApplier> attributes = FakeMob.attributes();

    EliteWorld(String... yamls) {
        when(world.getName()).thenReturn("w");
        when(world.getPlayers()).thenReturn(List.of());
        when(elites.get(anyString())).thenAnswer(call -> Optional.ofNullable(files.get(call.<String>getArgument(0))));
        when(elites.getAll()).thenAnswer(call -> List.copyOf(files.values()));
        when(variants.variantOf(any())).thenReturn(Optional.empty());
        for (String yaml : yamls) {
            EliteDefinition elite = elite(yaml);
            files.put(elite.id(), elite);
        }
    }

    static EliteDefinition elite(String yaml) {
        return EliteParserTest.elite(yaml);
    }

    FakeMob<Zombie> zombie(double health) {
        FakeMob<Zombie> zombie = new FakeMob<>(Zombie.class, EntityType.ZOMBIE, world, Map.of("max_health", health,
                "armor", 2.0, "movement_speed", 0.2, "scale", 1.0));
        when(zombie.entity.getBoundingBox()).thenReturn(new BoundingBox(0, 64, 0, 0.6, 65.95, 0.6));
        return zombie;
    }

    void variant(LivingEntity entity, VariantDefinition variant) {
        when(variants.variantOf(entity)).thenReturn(Optional.of(variant));
    }

    List<EliteDefinition> all(String... ids) {
        return java.util.Arrays.stream(ids).map(files::get).toList();
    }

    @Override
    public void close() {
        attributes.close();
    }

}
