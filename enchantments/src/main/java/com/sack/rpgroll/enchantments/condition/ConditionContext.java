package com.sack.rpgroll.enchantments.condition;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Datos disponibles para evaluar las condiciones de un encantamiento en el
 * momento en que su trigger se disparó. {@code target} es nulo cuando el
 * trigger no tiene un objetivo natural (ej. BLOCK_BREAK); {@code item} y
 * {@code event} también pueden serlo.
 */
public record ConditionContext(Player player, LivingEntity target, int level, Map<String, Double> levelData,
                               ItemStack item, Event event) {

    public ConditionContext(Player player, LivingEntity target) {
        this(player, target, 0, Map.of(), null, null);
    }

}
