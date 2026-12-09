package com.sack.rpgroll.dungeons.access;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.persistence.PersistentDataType;

import java.util.Comparator;
import java.util.Optional;

/** El NPC de entrada: un maniquí quieto e invulnerable que lleva el id de su mazmorra. */
public final class DungeonNpcs {

    public static final NamespacedKey KEY = new NamespacedKey("rpgroll-dungeons", "npc");

    private DungeonNpcs() {
    }

    public static Mannequin create(Location at, DungeonDefinition definition) {
        return at.getWorld().spawn(at, Mannequin.class, npc -> {
            npc.setImmovable(true);
            npc.setInvulnerable(true);
            npc.setGravity(false);
            npc.setCollidable(false);
            npc.setAI(false);
            npc.setPersistent(true);
            npc.setRemoveWhenFarAway(false);
            npc.customName(ComponentUtils.parse(definition.displayName()));
            npc.setCustomNameVisible(true);
            npc.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, definition.id());
        });
    }

    /** El id de mazmorra de un NPC, o nulo si la entidad no es uno. */
    public static String dungeonOf(Entity entity) {
        return entity.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
    }

    /** El NPC más cercano dentro de {@code radius} bloques. */
    public static Optional<Entity> nearest(Location at, double radius) {
        return at.getWorld().getNearbyEntities(at, radius, radius, radius).stream()
                .filter(e -> dungeonOf(e) != null)
                .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(at)));
    }
}
