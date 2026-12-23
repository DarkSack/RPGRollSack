package com.sack.rpgroll.enchantments.effect;

import com.sack.rpgroll.enchantments.condition.ConditionContext;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Datos disponibles para ejecutar los efectos de un encantamiento:
 * quién lo activó, contra quién (si aplica) y los datos numéricos del
 * nivel actual (para resolver placeholders "{clave}" en los params).
 * <p>
 * {@code item} y {@code slot} son el ítem encantado y dónde lo lleva el
 * jugador; {@code event} es el evento que disparó el trigger. Los efectos de
 * herramienta y de escudo los necesitan (qué bloque, qué golpe); los demás
 * los ignoran. Pueden ser null: en un proyectil, el arma que lo disparó ya no
 * tiene ranura. {@code at} es el punto donde pasó (dónde se clavó la flecha,
 * qué bloque se rompió) si no es el del objetivo, y {@code source} identifica
 * al encantamiento, su habilidad y su ranura.
 */
public record EffectContext(Player player, LivingEntity target, int level, Map<String, Double> levelData,
                            ItemStack item, EquipmentSlot slot, Event event, Location at,
                            String source) {

    public EffectContext(Player player, LivingEntity target, int level, Map<String, Double> levelData) {
        this(player, target, level, levelData, null, null, null, null, "");
    }

    /** Los mismos datos, para resolver condiciones y fórmulas. */
    public ConditionContext conditions() {
        return new ConditionContext(player, target, level, levelData, item, event);
    }

    /** El ítem encantado es el de la mano principal (herramientas y armas). */
    public boolean inMainHand() {
        return slot == EquipmentSlot.HAND;
    }

}
