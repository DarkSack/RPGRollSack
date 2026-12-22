package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Una criatura con PDC, vida y atributos que se comportan como los del juego. Los atributos, dentro de {@link #attributes}. */
public final class FakeMob<T extends LivingEntity> {

    private static final Map<LivingEntity, FakeMob<?>> ALL = new java.util.IdentityHashMap<>();

    public final T entity;
    public final Map<NamespacedKey, Object> data = new HashMap<>();
    public final Map<String, AttributeInstance> attributes = new LinkedHashMap<>();
    public double health;

    public FakeMob(Class<T> type, EntityType kind, World world, Map<String, Double> bases) {

        entity = mock(type);
        ALL.put(entity, this);
        bases.forEach((name, base) -> attributes.put(name, attribute(base)));
        health = value("max_health");

        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(call -> data.put(call.getArgument(0), call.getArgument(2))).when(pdc)
                .set(any(NamespacedKey.class), any(PersistentDataType.class), any());
        when(pdc.get(any(NamespacedKey.class), any(PersistentDataType.class)))
                .thenAnswer(call -> data.get(call.<NamespacedKey>getArgument(0)));
        when(pdc.has(any(NamespacedKey.class)))
                .thenAnswer(call -> data.containsKey(call.<NamespacedKey>getArgument(0)));
        when(pdc.has(any(NamespacedKey.class), any(PersistentDataType.class)))
                .thenAnswer(call -> data.containsKey(call.<NamespacedKey>getArgument(0)));
        doAnswer(call -> data.remove(call.<NamespacedKey>getArgument(0))).when(pdc).remove(any(NamespacedKey.class));

        when(entity.getPersistentDataContainer()).thenReturn(pdc);
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.getType()).thenReturn(kind);
        when(entity.getWorld()).thenReturn(world);
        when(entity.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 0));
        when(entity.isValid()).thenReturn(true);
        when(entity.getHealth()).thenAnswer(call -> health);
        doAnswer(call -> health = call.getArgument(0)).when(entity).setHealth(anyDouble());
    }

    public static NamespacedKey key(String name) {
        return new NamespacedKey("rpgroll-mobs", name);
    }

    public double value(String attribute) {
        return attributes.containsKey(attribute) ? attributes.get(attribute).getValue() : 0;
    }

    /** Los atributos salen del registro del servidor, que en una prueba no hay: aquí salen de cada criatura. */
    public static MockedStatic<VariantApplier> attributes() {
        MockedStatic<VariantApplier> applier = mockStatic(VariantApplier.class, CALLS_REAL_METHODS);
        applier.when(() -> VariantApplier.instance(any(), any())).thenAnswer(call -> {
            FakeMob<?> mob = ALL.get(call.<LivingEntity>getArgument(0));
            return mob == null ? null : mob.attributes.get(call.<String>getArgument(1).toLowerCase(Locale.ROOT));
        });
        applier.when(() -> VariantApplier.instances(any())).thenAnswer(call -> {
            FakeMob<?> mob = ALL.get(call.<LivingEntity>getArgument(0));
            return mob == null ? List.of() : List.copyOf(mob.attributes.values());
        });
        return applier;
    }

    private static AttributeInstance attribute(double initial) {

        double[] base = {initial};
        Map<NamespacedKey, AttributeModifier> modifiers = new LinkedHashMap<>();
        AttributeInstance instance = mock(AttributeInstance.class);

        when(instance.getBaseValue()).thenAnswer(call -> base[0]);
        doAnswer(call -> base[0] = call.getArgument(0)).when(instance).setBaseValue(anyDouble());
        when(instance.getModifiers()).thenAnswer(call -> new ArrayList<>(modifiers.values()));
        doAnswer(call -> {
            AttributeModifier modifier = call.getArgument(0);
            // Como el servidor: la misma clave dos veces es un error.
            if (modifiers.putIfAbsent(modifier.getKey(), modifier) != null) {
                throw new IllegalArgumentException("Modifier is already applied on this attribute!");
            }
            return null;
        }).when(instance).addModifier(any());
        doAnswer(call -> modifiers.remove(call.<net.kyori.adventure.key.Key>getArgument(0))).when(instance)
                .removeModifier(any(net.kyori.adventure.key.Key.class));
        doAnswer(call -> modifiers.remove(call.<AttributeModifier>getArgument(0).getKey())).when(instance)
                .removeModifier(any(AttributeModifier.class));
        when(instance.getValue()).thenAnswer(call -> {
            double add = base[0] + sum(modifiers, AttributeModifier.Operation.ADD_NUMBER);
            double total = add * (1 + sum(modifiers, AttributeModifier.Operation.ADD_SCALAR));
            for (AttributeModifier modifier : modifiers.values()) {
                if (modifier.getOperation() == AttributeModifier.Operation.MULTIPLY_SCALAR_1) {
                    total *= 1 + modifier.getAmount();
                }
            }
            return total;
        });
        return instance;
    }

    private static double sum(Map<NamespacedKey, AttributeModifier> modifiers, AttributeModifier.Operation operation) {
        return modifiers.values().stream().filter(m -> m.getOperation() == operation)
                .mapToDouble(AttributeModifier::getAmount).sum();
    }

}
