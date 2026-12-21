package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.behavior.TraitEngine;
import com.sack.rpgroll.mobs.overhaul.variant.StatPlan;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Pone y quita los modificadores de élite: PDC {@code elites} y, por cada uno, modificadores de atributo con su propia
 * clave, encima de lo que ya traiga (variante, rareza, dificultad). Sin nombre visible.
 */
public final class EliteApplier {

    private static final NamespacedKey KEY = new NamespacedKey("rpgroll-mobs", "elites");
    private static final String PREFIX = "elite_";

    private final TraitEngine traits;
    private final VariantRuntime variants;

    public EliteApplier(TraitEngine traits, VariantRuntime variants) {
        this.traits = traits;
        this.variants = variants;
    }

    /** Ids que lleva, existan o no todavía. */
    public List<String> ids(LivingEntity entity) {
        String ids = entity.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        return ids == null || ids.isEmpty() ? List.of() : List.of(ids.split(","));
    }

    /** Se los pone a una que no lleva ninguno, y la deja con toda la vida. */
    public void apply(LivingEntity entity, List<EliteDefinition> elites) {

        entity.getPersistentDataContainer().set(KEY, PersistentDataType.STRING,
                elites.stream().map(EliteDefinition::id).collect(Collectors.joining(",")));

        for (EliteDefinition elite : elites) {
            elite.add().forEach((stat, amount) -> modify(entity, stat, PREFIX + elite.id(), amount,
                    Operation.ADD_NUMBER));
            // Otra clave: en un atributo no caben dos con la misma, y un id no puede llevar '/'.
            elite.multipliers().forEach((stat, factor) -> modify(entity, stat, PREFIX + elite.id() + "/multiplier",
                    factor - 1, Operation.MULTIPLY_SCALAR_1));
        }

        AttributeInstance health = VariantApplier.instance(entity, "max_health");
        if (health != null) {
            entity.setHealth(health.getValue());
        }
        applyTraits(entity, elites);
    }

    /** Efectos permanentes y silencio de sus rasgos; repetirlo no cambia nada. */
    void applyTraits(LivingEntity entity, List<EliteDefinition> elites) {
        elites.forEach(elite -> traits.onApply(entity, elite.behavior()));
    }

    private static void modify(LivingEntity entity, String stat, String key, double amount, Operation operation) {
        AttributeInstance instance = VariantApplier.instance(entity, StatPlan.attribute(stat));
        if (instance != null) {
            instance.addModifier(new AttributeModifier(new NamespacedKey("rpgroll-mobs", key), amount, operation));
        }
    }

    /** Le quita todos, también los de archivos que ya no existen. La rareza, la dificultad y la variante se quedan. */
    public void strip(LivingEntity entity) {

        for (AttributeInstance instance : VariantApplier.instances(entity)) {
            for (AttributeModifier modifier : List.copyOf(instance.getModifiers())) {
                if (modifier.getKey().getNamespace().equals("rpgroll-mobs")
                        && modifier.getKey().getKey().startsWith(PREFIX)) {
                    instance.removeModifier(modifier);
                }
            }
        }

        if (ids(entity).isEmpty()) {
            return;
        }
        entity.getPersistentDataContainer().remove(KEY);

        AttributeInstance health = VariantApplier.instance(entity, "max_health");
        if (health != null && entity.getHealth() > health.getValue()) {
            entity.setHealth(health.getValue());
        }
        traits.onStrip(entity);
        variants.variantOf(entity).ifPresent(variant -> traits.onApply(entity, variant));
    }

    /** ¿Los admite, con lo que ya lleva encima? Que se la pueda matar a tiempo y, si crece, que quepa donde está. */
    public boolean fits(LivingEntity entity, List<EliteDefinition> elites, EliteRules.Limits limits) {

        double taken = 1;
        double heals = 0;
        for (EliteDefinition elite : elites) {
            taken *= 1 - resistance(elite.behavior().resistances());
            heals += elite.healsPerSecond();
        }
        taken *= 1 - variants.variantOf(entity).map(variant -> resistance(variant.resistances())).orElse(0.0);

        if (Endurance.seconds(with(entity, "MAX_HEALTH", elites), with(entity, "ARMOR", elites),
                with(entity, "ARMOR_TOUGHNESS", elites), (1 - taken) * 100, heals, limits) > limits.maxSeconds()) {
            return false;
        }

        double scale = with(entity, "SCALE", elites);
        return scale <= with(entity, "SCALE", List.of())
                || scale <= limits.maxScale() + 1e-6 && !entity.getWorld().hasCollisionsIn(grown(entity, scale));
    }

    /** De 0 a 1, contra un golpe cuerpo a cuerpo. */
    private static double resistance(Map<String, Double> resistances) {
        return Math.min(1, resistances.getOrDefault("entity_attack", 0.0) / 100);
    }

    /** Lo que valdría un atributo si llevara además {@code elites}. */
    private static double with(LivingEntity entity, String attribute, List<EliteDefinition> elites) {

        AttributeInstance instance = VariantApplier.instance(entity, attribute);
        if (instance == null) {
            return 0;
        }
        double sum = instance.getBaseValue();
        double scalar = 1;
        double product = 1;
        for (AttributeModifier modifier : instance.getModifiers()) {
            switch (modifier.getOperation()) {
                case ADD_NUMBER -> sum += modifier.getAmount();
                case ADD_SCALAR -> scalar += modifier.getAmount();
                case MULTIPLY_SCALAR_1 -> product *= 1 + modifier.getAmount();
            }
        }
        for (EliteDefinition elite : elites) {
            sum += of(elite.add(), attribute, 0);
            product *= of(elite.multipliers(), attribute, 1);
        }
        return sum * scalar * product;
    }

    private static double of(Map<String, Double> stats, String attribute, double missing) {
        return stats.entrySet().stream().filter(stat -> StatPlan.attribute(stat.getKey()).equals(attribute))
                .map(Map.Entry::getValue).findFirst().orElse(missing);
    }

    /** Al aparecer, su caja todavía no cuenta el tamaño que le dio la rareza: se agranda por el tamaño entero. */
    private static BoundingBox grown(LivingEntity entity, double scale) {
        BoundingBox box = entity.getBoundingBox();
        double side = box.getWidthX() * (scale - 1) / 2;
        return box.expand(side, 0, side, side, box.getHeight() * (scale - 1), side);
    }

}
