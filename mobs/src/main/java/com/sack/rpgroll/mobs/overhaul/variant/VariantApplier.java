package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.reskin.EntityReskin;
import com.sack.rpgroll.common.reskin.EntityReskinService;
import com.sack.rpgroll.mobs.core.MobSkin;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.api.MobVariantApplyEvent;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Convierte una criatura vanilla en una variante sobre la misma entidad:
 * PDC {@code variant}, modificadores {@code rpgroll-mobs:variant}, vida al
 * nuevo máximo, skin o modelo. Sin nombre. {@link #strip} lo deshace.
 */
public final class VariantApplier {

    private final Plugin plugin;
    private final NamespacedKey variantKey;
    private final NamespacedKey skinKey;
    private final NamespacedKey modifierKey;

    /** Rasgos (Task 11): se llama tras aplicar stats; lo registra quien conoce los rasgos. */
    private BiConsumer<LivingEntity, VariantDefinition> traitHook = (entity, variant) -> {
    };

    private Consumer<LivingEntity> stripHook = entity -> {
    };

    /** Pone el modelo si toca (tope por jugador): lo decide {@link VariantRuntime}. */
    private BiConsumer<LivingEntity, VariantDefinition> modelHook = (entity, variant) -> {
    };

    public VariantApplier(Plugin plugin) {
        this.plugin = plugin;
        this.variantKey = new NamespacedKey(plugin, "variant");
        this.skinKey = new NamespacedKey(plugin, "variant-skin");
        this.modifierKey = new NamespacedKey(plugin, "variant");
    }

    public void traitHook(BiConsumer<LivingEntity, VariantDefinition> traitHook) {
        this.traitHook = traitHook;
    }

    /** Lo contrario de {@link #traitHook}: se llama al dejar la criatura vanilla. */
    public void stripHook(Consumer<LivingEntity> stripHook) {
        this.stripHook = stripHook;
    }

    public void modelHook(BiConsumer<LivingEntity, VariantDefinition> modelHook) {
        this.modelHook = modelHook;
    }

    public NamespacedKey variantKey() {
        return variantKey;
    }

    public Optional<String> variantId(LivingEntity entity) {
        return Optional.ofNullable(entity.getPersistentDataContainer().get(variantKey, PersistentDataType.STRING));
    }

    /** @return false si un plugin canceló {@link MobVariantApplyEvent}; la criatura queda vanilla */
    public boolean apply(LivingEntity entity, VariantDefinition variant) {

        MobVariantApplyEvent event = new MobVariantApplyEvent(entity, variant.id());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }

        entity.getPersistentDataContainer().set(variantKey, PersistentDataType.STRING, variant.id());

        Map<String, Double> base = new HashMap<>();
        for (String name : StatPlan.attributes(variant).values()) {
            AttributeInstance instance = instance(entity, name);
            if (instance != null) {
                base.put(name, instance.getBaseValue());
            }
        }

        for (StatChange change : StatPlan.compute(base, variant)) {
            AttributeInstance instance = instance(entity, change.attribute());
            if (instance != null) {
                instance.removeModifier(modifierKey);
                instance.addModifier(new AttributeModifier(modifierKey, change.amount(),
                        AttributeModifier.Operation.valueOf(change.operation())));
            }
        }

        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) {
            entity.setHealth(maxHealth.getValue());
        }

        List<MobSkin> skins = variant.model().skins();
        if (!skins.isEmpty()) {
            entity.getPersistentDataContainer().set(skinKey, PersistentDataType.STRING, rollSkin(skins).id());
        }

        traitHook.accept(entity, variant);
        attachVisuals(entity, variant);
        return true;
    }

    /** Deja la criatura vanilla: sin modificadores, sin PDC, sin modelo ni skin. */
    public void strip(LivingEntity entity) {

        instances(entity).forEach(instance -> instance.removeModifier(modifierKey));

        AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null && entity.getHealth() > maxHealth.getValue()) {
            entity.setHealth(maxHealth.getValue());
        }

        stripHook.accept(entity);
        entity.getPersistentDataContainer().remove(variantKey);
        entity.getPersistentDataContainer().remove(skinKey);
        Originals.forget(entity);
        EntityReskinService.remove(entity);
        ModelsIntegration.remove(entity);
    }

    /**
     * Skin y modelo, al tick siguiente: al aparecer, los pasajeros necesitan la entidad ya añadida,
     * y al cargar el chunk Paper no deja tocarla (ya es válida, pero suelta una traza en consola).
     */
    public void attachVisuals(LivingEntity entity, VariantDefinition variant) {

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!entity.isValid()) {
                return;
            }
            EntityReskinService.ensureAttached(plugin, entity, activeReskin(entity, variant));
            modelHook.accept(entity, variant);
        });
    }

    private EntityReskin activeReskin(LivingEntity entity, VariantDefinition variant) {

        String skinId = entity.getPersistentDataContainer().get(skinKey, PersistentDataType.STRING);
        if (skinId == null) {
            return EntityReskin.NONE;
        }

        return variant.model().skins().stream()
                .filter(skin -> skin.id().equals(skinId))
                .findFirst()
                .map(MobSkin::reskin)
                .orElse(EntityReskin.NONE);
    }

    private static MobSkin rollSkin(List<MobSkin> skins) {

        double total = skins.stream().mapToDouble(MobSkin::weight).sum();
        double roll = ThreadLocalRandom.current().nextDouble(total);

        for (MobSkin skin : skins) {
            roll -= skin.weight();
            if (roll < 0) {
                return skin;
            }
        }

        return skins.get(skins.size() - 1);
    }

    public static boolean attributeExists(String name) {
        return attribute(name) != null;
    }

    /** Todos los atributos que tiene. */
    public static List<AttributeInstance> instances(LivingEntity entity) {
        return Registry.ATTRIBUTE.stream().map(entity::getAttribute).filter(Objects::nonNull).toList();
    }

    /** Por su nombre; {@code null} si no lo tiene. */
    public static AttributeInstance instance(LivingEntity entity, String name) {
        Attribute attribute = attribute(name);
        return attribute == null ? null : entity.getAttribute(attribute);
    }

    /** {@code null} si el nombre no es un atributo (o ni siquiera vale como clave). */
    @SuppressWarnings("deprecation")
    private static Attribute attribute(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.ATTRIBUTE.get(key);
    }

}
