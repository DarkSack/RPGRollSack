package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.item.CookingItems;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** El de verdad. Los modificadores son temporales: si se quita el plugin, no queda ninguno en el jugador. */
public final class PlayerBody implements NutritionService.Body {

    private static Attribute attribute(String name) {
        return switch (name) {
            case "mining_speed" -> Attribute.BLOCK_BREAK_SPEED;
            case "attack_speed" -> Attribute.ATTACK_SPEED;
            case "attack_damage" -> Attribute.ATTACK_DAMAGE;
            case "movement_speed" -> Attribute.MOVEMENT_SPEED;
            case "max_health" -> Attribute.MAX_HEALTH;
            default -> throw new IllegalArgumentException(name);
        };
    }

    @Override
    public void attribute(Player player, String key, String attribute, double amount) {
        AttributeInstance instance = player.getAttribute(attribute(attribute));
        if (instance == null) {
            return;
        }
        NamespacedKey id = new NamespacedKey(CookingItems.NAMESPACE, key);
        instance.removeModifier(id);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(id, amount, attribute.equals("max_health")
                    ? AttributeModifier.Operation.ADD_NUMBER : AttributeModifier.Operation.ADD_SCALAR, EquipmentSlotGroup.ANY));
        }
        if (attribute.equals("max_health") && player.getHealth() > instance.getValue()) {
            player.setHealth(instance.getValue());
        }
    }

    @Override
    public double maxHealth(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
        return instance == null ? 20 : instance.getValue();
    }

    private static PotionEffectType type(String name) {
        return Registry.MOB_EFFECT.get(NamespacedKey.minecraft(name));
    }

    /** Ambiental y sin partículas: así se distingue la nuestra. Si ya hay una mejor o más larga, Minecraft deja esa. */
    @Override
    public void potion(Player player, String type, int level, int ticks) {
        PotionEffectType found = type(type);
        if (found != null) {
            player.addPotionEffect(new PotionEffect(found, ticks, level - 1, true, false, true));
        }
    }

    @Override
    public void endPotion(Player player, String type, int level, int ticksLeft) {
        PotionEffectType found = type(type);
        PotionEffect now = found == null ? null : player.getPotionEffect(found);
        if (now != null && ours(now, level, ticksLeft)) {
            player.removePotionEffect(found);
        }
    }

    static boolean ours(PotionEffect now, int level, int ticksLeft) {
        return !now.isInfinite() && now.isAmbient() && !now.hasParticles() && now.getAmplifier() == level - 1
                && now.getDuration() <= ticksLeft + NutritionService.PERIOD;
    }
}
