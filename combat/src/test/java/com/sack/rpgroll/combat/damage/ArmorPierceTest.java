package com.sack.rpgroll.combat.damage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

@SuppressWarnings("deprecation")
class ArmorPierceTest {

    private final Map<DamageModifier, Double> parts = new EnumMap<>(DamageModifier.class);

    private EntityDamageEvent event(double absorption) {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        LivingEntity victim = mock(LivingEntity.class);
        when(victim.getAbsorptionAmount()).thenReturn(absorption);
        when(event.getEntity()).thenReturn(victim);
        when(event.isApplicable(any())).thenAnswer(i -> parts.containsKey(i.<DamageModifier>getArgument(0)));
        when(event.getDamage(any(DamageModifier.class))).thenAnswer(i -> parts.get(i.<DamageModifier>getArgument(0)));
        doAnswer(i -> parts.put(i.getArgument(0), i.getArgument(1))).when(event)
                .setDamage(any(DamageModifier.class), anyDouble());
        return event;
    }

    private double total() {
        return parts.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    /** 20 de daño, la armadura para 10, Protección la mitad de lo que pasa: 5. Con la mitad de armadura, 7,5. */
    @Test
    void theArmorStopsLessAndProtectionSeesTheRest() {
        parts.putAll(Map.of(DamageModifier.BASE, 20.0, DamageModifier.ARMOR, -10.0, DamageModifier.MAGIC, -5.0));
        ArmorPierce.apply(event(0), 0.5);
        assertEquals(-5, parts.get(DamageModifier.ARMOR), 1e-9);
        assertEquals(7.5, total(), 1e-9);
    }

    /** La guardia va antes que la armadura: lo que paró no vuelve. */
    @Test
    void whatTheGuardStoppedStaysStopped() {
        parts.putAll(Map.of(DamageModifier.BASE, 20.0, DamageModifier.BLOCKING, -10.0, DamageModifier.ARMOR, -5.0));
        ArmorPierce.apply(event(0), 1);
        assertEquals(10, total(), 1e-9);
    }

    @Test
    void theAbsorptionHeartsTakeTheExtraToo() {
        parts.putAll(Map.of(DamageModifier.BASE, 10.0, DamageModifier.ARMOR, -5.0, DamageModifier.ABSORPTION, -5.0));
        ArmorPierce.apply(event(8), 1);
        assertEquals(-8, parts.get(DamageModifier.ABSORPTION), 1e-9);
        assertEquals(2, total(), 1e-9);
    }

    @Test
    void withoutPenetrationOrArmorNothingChanges() {
        parts.putAll(Map.of(DamageModifier.BASE, 10.0, DamageModifier.ARMOR, -5.0));
        EntityDamageEvent event = event(0);
        ArmorPierce.apply(event, 0);
        parts.remove(DamageModifier.ARMOR);
        ArmorPierce.apply(event, 0.5);
        parts.put(DamageModifier.ARMOR, 0.0);
        ArmorPierce.apply(event, 0.5);
        verify(event, never()).setDamage(any(DamageModifier.class), anyDouble());
    }
}
