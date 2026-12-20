package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Goat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityBreedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La cría sale como uno de sus padres, al azar. */
class OffspringTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final VariantApplier applier = mock(VariantApplier.class);
    private final Cow mother = mock(Cow.class);
    private final Cow father = mock(Cow.class);
    private final Cow child = mock(Cow.class);
    private boolean fromMother = true;
    private boolean fits = true;
    private final Offspring offspring = new Offspring(runtime, applier, (entity, variant) -> fits, () -> fromMother);

    private static VariantDefinition variant(String extra) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("id: highland_cow\nentity: COW\n" + extra);
        return new VariantParser().parse(yaml);
    }

    @BeforeEach
    void setUp() throws Exception {
        when(child.getType()).thenReturn(EntityType.COW);
        when(runtime.variantOf(any())).thenReturn(Optional.empty());
        has(mother, variant(""));
    }

    private void has(LivingEntity parent, VariantDefinition variant) {
        when(runtime.variantOf(parent)).thenReturn(Optional.of(variant));
    }

    private void breed(LivingEntity baby) {
        EntityBreedEvent event = mock(EntityBreedEvent.class);
        when(event.getMother()).thenReturn(mother);
        when(event.getFather()).thenReturn(father);
        when(event.getEntity()).thenReturn(baby);
        offspring.onBreed(event);
    }

    @Test
    void theChildTakesAParentsVariant() throws Exception {
        VariantDefinition variant = variant("");
        has(mother, variant);
        breed(child);
        verify(applier).apply(child, variant);
    }

    @Test
    void aVanillaParentGivesAVanillaChild() {
        fromMother = false;
        breed(child);
        verify(applier, never()).apply(any(), any());
    }

    @Test
    void inheritFalseStops() throws Exception {
        has(mother, variant("inherit: false"));
        breed(child);
        verify(applier, never()).apply(any(), any());
    }

    /** {@code forbid: [BABY]} también vale para las que nacen. */
    @Test
    void aVariantWithoutBabiesHasNone() {
        fits = false;
        breed(child);
        verify(applier, never()).apply(any(), any());
    }

    @Test
    void anotherSpeciesIsIgnored() {
        Goat goat = mock(Goat.class);
        when(goat.getType()).thenReturn(EntityType.GOAT);
        breed(goat);
        verify(applier, never()).apply(any(), any());
    }
}
