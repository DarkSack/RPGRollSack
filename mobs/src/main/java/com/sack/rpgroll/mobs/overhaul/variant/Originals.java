package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Las criaturas propias ({@code original: true}) sobre una vanilla que les pone la IA. No se guardan con el chunk, para
 * no llenar el mundo: se van al descargarse, salvo que alguien se quede con ellas.
 */
public final class Originals {

    /** Para reconocerla aunque su variante ya no exista. */
    private static final NamespacedKey MARK = new NamespacedKey("rpgroll-mobs", "original");

    /** Al nacer, en difícil, algún zombi sale líder: hasta el cuádruple de vida, y llama a otros al golpearlo. */
    private static final NamespacedKey LEADER = NamespacedKey.minecraft("leader_zombie_bonus");

    private Originals() {
    }

    public static boolean is(LivingEntity entity) {
        return entity.getPersistentDataContainer().has(MARK);
    }

    /** Antes de entrar al mundo: quien escuche su aparición ya la ve como lo que es, y el cliente no ve a su base. */
    public static void born(LivingEntity entity, NamespacedKey variantKey, String variantId) {
        entity.getPersistentDataContainer().set(variantKey, PersistentDataType.STRING, variantId);
        entity.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
        entity.setPersistent(false);
        if (entity instanceof Ageable ageable) {
            ageable.setAdult();
        }
        demoteLeader(entity);
        // Lo que lleve después lo habrá recogido.
        if (entity.getEquipment() != null) {
            entity.getEquipment().clear();
        }
        entity.leaveVehicle();
        entity.eject();
        ModelsIntegration.conceal(entity);
    }

    /** Adulta y sola: el juego hace nacer a su base, a veces, cría, montada en un pollo o con un jinete encima. */
    public static void alone(LivingEntity entity) {
        if (entity instanceof Ageable ageable) {
            ageable.setAdult();
        }
        List<Entity> others = new ArrayList<>(entity.getPassengers());
        if (entity.getVehicle() != null) {
            others.add(entity.getVehicle());
        }
        entity.leaveVehicle();
        entity.eject();
        // Lo que nació con ella sobra; el pollo de una aldea ya estaba ahí.
        others.stream().filter(other -> other.getTicksLived() <= 1).forEach(Entity::remove);
    }

    /** La vida de una criatura definida en YAML es la que dice su archivo, no la de un zombi líder. */
    public static void demoteLeader(LivingEntity entity) {
        if (entity instanceof Zombie) {
            for (String name : List.of("max_health", "spawn_reinforcements")) {
                AttributeInstance attribute = VariantApplier.instance(entity, name);
                if (attribute != null) {
                    attribute.removeModifier(LEADER);
                }
            }
        }
    }

    /** Con nombre, atada o con algo que recogió, ya es de alguien: no se borra nunca. */
    public static boolean leaves(LivingEntity entity) {
        return !entity.isPersistent() && entity.customName() == null && !entity.isLeashed();
    }

    /** Desde ahora se guarda con el mundo. */
    public static void keep(LivingEntity entity) {
        entity.setPersistent(true);
    }

    /** Deja de ser original. */
    static void forget(LivingEntity entity) {
        entity.getPersistentDataContainer().remove(MARK);
    }
}
