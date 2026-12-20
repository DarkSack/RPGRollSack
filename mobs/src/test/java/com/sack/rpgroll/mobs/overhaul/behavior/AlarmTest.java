package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Parrot;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@code alarm:} en un rasgo: avisa de los hostiles que tiene cerca. */
class AlarmTest {

    private final World world = mock(World.class);
    private final Parrot owl = mock(Parrot.class);

    private void tick(int lived, Entity... near) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: a, alarm: {distance: 16, every-seconds: 6, sound: entity.allay.hurt, pitch: 0.5}}");
        TraitDefinition trait = new TraitParser().parse(yaml);
        assertTrue(trait.periodic());
        when(owl.getWorld()).thenReturn(world);
        when(owl.getLocation()).thenReturn(new Location(world, 0, 70, 0));
        when(owl.getTicksLived()).thenReturn(lived);
        when(owl.getNearbyEntities(16, 16, 16)).thenReturn(List.of(near));
        new YamlTrait(trait, mock(MobContextTags.class)).onTick(owl, mock(VariantDefinition.class));
    }

    private void heard(int times) {
        verify(world, times == 0 ? never() : times(times)).playSound(any(Location.class), eq("entity.allay.hurt"),
                eq(SoundCategory.NEUTRAL), eq(1f), eq(0.5f));
    }

    @Test
    void warnsOfHostilesOnly() throws Exception {
        tick(120, mock(Cow.class));
        heard(0);
        tick(125, mock(Cow.class), mock(Zombie.class));
        heard(1);
    }

    @Test
    void doesNotRepeatItEveryPass() throws Exception {
        for (int lived = 120; lived < 240; lived += 10) {
            tick(lived, mock(Zombie.class));
        }
        heard(1);
    }
}
