package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Zombie;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EliteApplierTest {

    private final EliteWorld w = new EliteWorld("{id: giant, multipliers: {scale: 1.4, health: 1.5, movement: 0.85}}",
            "{id: armored, add: {armor: 6}, multipliers: {movement: 0.9, armor: 1.5}}",
            "{id: tank, resistances: {entity_attack: 60}}", "{id: healer, heals-per-second: 9}",
            "{id: swift, multipliers: {movement: 1.25}}");

    @AfterEach
    void tearDown() {
        w.close();
    }

    @Test
    void putsAttributesHealthAndTraits() {
        FakeMob<Zombie> zombie = w.zombie(20);
        w.applier.apply(zombie.entity, w.all("giant", "armored"));
        assertEquals(30, zombie.value("max_health"), 1e-9);
        assertEquals(30, zombie.health, 1e-9);
        assertEquals(12, zombie.value("armor"), 1e-9);
        assertEquals(0.2 * 0.85 * 0.9, zombie.value("movement_speed"), 1e-9);
        assertEquals(List.of("giant", "armored"), w.applier.ids(zombie.entity));
        verify(w.traits).onApply(zombie.entity, w.files.get("giant").behavior());
    }

    @Test
    void stripLeavesTheAttributesAsTheyWere() {
        FakeMob<Zombie> zombie = w.zombie(20);
        w.applier.apply(zombie.entity, w.all("giant", "armored"));
        w.applier.strip(zombie.entity);
        assertEquals(20, zombie.value("max_health"));
        assertEquals(20, zombie.health);
        assertEquals(2, zombie.value("armor"));
        assertEquals(1, zombie.value("scale"));
        assertEquals(0.2, zombie.value("movement_speed"));
        assertTrue(zombie.data.isEmpty());
    }

    /** Quien borró el archivo sigue teniendo criaturas con su huella; lo de los demás no se toca. */
    @Test
    void stripAlsoRemovesUnknownOnes() {
        FakeMob<Zombie> zombie = w.zombie(20);
        for (String key : List.of("elite_borrado", "difficulty")) {
            zombie.attributes.get("armor").addModifier(new AttributeModifier(FakeMob.key(key), 3,
                    AttributeModifier.Operation.ADD_NUMBER));
        }
        w.applier.strip(zombie.entity);
        assertEquals(5, zombie.value("armor"));
    }

    /** El rasgo de su variante usa los mismos efectos: vuelve a ponerse. */
    @Test
    void stripKeepsWhatItsVariantHad() {
        FakeMob<Zombie> zombie = w.zombie(20);
        VariantDefinition variant = mock(VariantDefinition.class);
        w.variant(zombie.entity, variant);
        w.applier.apply(zombie.entity, w.all("swift"));
        w.applier.strip(zombie.entity);
        InOrder order = inOrder(w.traits);
        order.verify(w.traits).onStrip(zombie.entity);
        order.verify(w.traits).onApply(zombie.entity, variant);
    }

    @Test
    void aNormalOneIsNotTouched() {
        FakeMob<Zombie> zombie = w.zombie(20);
        w.applier.strip(zombie.entity);
        verify(w.traits, never()).onStrip(any());
        verify(zombie.entity, never()).setHealth(20);
    }

    private boolean fits(FakeMob<Zombie> zombie, String... ids) {
        return w.applier.fits(zombie.entity, w.all(ids), EliteRules.Limits.DEFAULTS);
    }

    /** 330 aguantan 30 s; con el 60 % de resistencia, 75. */
    @Test
    void mustBeKillable() {
        FakeMob<Zombie> zombie = w.zombie(330);
        assertTrue(fits(zombie, "swift"));
        assertFalse(fits(zombie, "tank"));
        assertFalse(fits(zombie, "healer"));
        assertTrue(fits(w.zombie(20), "tank"));
        assertFalse(fits(w.zombie(20), "tank", "healer"));
    }

    @Test
    void theArmourOfItsVariantCounts() {
        FakeMob<Zombie> zombie = w.zombie(330);
        VariantDefinition variant = mock(VariantDefinition.class);
        when(variant.resistances()).thenReturn(java.util.Map.of("entity_attack", 50.0));
        w.variant(zombie.entity, variant);
        assertFalse(fits(zombie, "swift"));
    }

    @Test
    void theGiantNeedsRoom() {
        FakeMob<Zombie> zombie = w.zombie(20);
        assertTrue(fits(zombie, "giant"));
        when(w.world.hasCollisionsIn(any(BoundingBox.class))).thenAnswer(
                call -> call.<BoundingBox>getArgument(0).getMaxY() > 66.5);
        assertFalse(fits(zombie, "giant"));
        assertTrue(fits(zombie, "swift"));
    }

    @Test
    void theGiantHasACeiling() {
        FakeMob<Zombie> galactic = w.zombie(20);
        galactic.attributes.get("scale").setBaseValue(1.25);
        assertFalse(fits(galactic, "giant"));
        galactic.attributes.get("scale").setBaseValue(2);
        assertTrue(fits(galactic, "swift"));
    }

}
