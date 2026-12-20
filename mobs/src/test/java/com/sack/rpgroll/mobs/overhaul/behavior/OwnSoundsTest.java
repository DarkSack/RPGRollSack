package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.FaunaSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@code sounds:}: un ciervo no muge. */
class OwnSoundsTest {

    private static final String SOUNDS =
            ", sounds: {ambient: entity.goat.ambient, hurt: entity.goat.hurt, death: entity.goat.death, every: 8}";

    private final World world = mock(World.class);
    private final Cow deer = mock(Cow.class);
    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final OwnSounds sounds = new OwnSounds(runtime);
    private final List<String> heard = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(deer.getWorld()).thenReturn(world);
        when(deer.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(deer.getHealth()).thenReturn(10.0);
        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(deer.getPersistentDataContainer()).thenReturn(data);
        doAnswer(call -> heard.add(call.getArgument(1))).when(world).playSound(any(Location.class), anyString(),
                any(SoundCategory.class), anyFloat(), anyFloat());
    }

    private VariantDefinition variant(String more) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: deer, entity: COW" + more + "}");
        VariantDefinition variant = new VariantParser().parse(yaml);
        when(runtime.variantOf(deer)).thenReturn(Optional.of(variant));
        return variant;
    }

    private void hit(double damage) {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(deer);
        when(event.getFinalDamage()).thenReturn(damage);
        sounds.onHurt(event);
    }

    private void die() {
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(deer);
        sounds.onDeath(event);
    }

    @Test
    void itsBaseIsSilent() throws Exception {
        TraitEngine engine = new TraitEngine(runtime, mock(MobContextTags.class), mock(TraitManager.class));
        engine.onApply(deer, variant(""));
        verify(deer, never()).setSilent(true);
        engine.onApply(deer, variant(SOUNDS));
        verify(deer).setSilent(true);
    }

    @Test
    void hurtAndDeathSound() throws Exception {
        variant(SOUNDS);
        hit(3);
        hit(0);
        hit(10);
        die();
        assertEquals(List.of("entity.goat.hurt", "entity.goat.death"), heard);
    }

    @Test
    void withoutTheSectionNothingChanges() throws Exception {
        variant("");
        hit(3);
        die();
        assertEquals(List.of(), heard);
    }

    /** El ticker pasa cada medio segundo: suena de media cada {@code every}, ni al nacer ni dos veces seguidas. */
    @Test
    void ambientIsNotEveryPass() {
        VariantState state = new VariantState();
        assertFalse(state.ambientDue(8000, 100_000, 0.5));
        assertFalse(state.ambientDue(8000, 107_999, 0.5));
        assertTrue(state.ambientDue(8000, 108_000, 0.0));
        assertFalse(state.ambientDue(8000, 111_999, 0.0));
        assertTrue(state.ambientDue(8000, 112_000, 1.0));
        assertFalse(state.ambientDue(8000, 123_999, 1.0));
    }

    /** Apagar las habilidades de los animales no puede quitarles la voz. */
    @Test
    void faunaKeepsItsSounds() throws Exception {
        assertNotNull(FaunaSettings.OFF.apply(variant(SOUNDS)).rules().sounds());
    }
}
