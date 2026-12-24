package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.Absorbed;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.util.BoundingBox;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** {@link ZoneWorld} de verdad. */
public final class BukkitZoneWorld extends BukkitWorldAccess implements ZoneWorld {
    /** Donde GriefPrevention apunta de quién es lo que soltó alguien al morir. */
    private static final String GRIEF_PREVENTION = "GP_ITEMOWNER";

    private static <T extends Entity> Stream<T> around(BlockPos c, int radius, Class<T> type) {
        BoundingBox box = new BoundingBox(c.x() - radius, c.y() - radius, c.z() - radius,
                c.x() + radius + 1, c.y() + radius + 1, c.z() + radius + 1);
        return Bukkit.getWorld(c.world()).getNearbyEntities(box, type::isInstance).stream().map(type::cast).filter(Entity::isValid);
    }

    private static BlockPos at(Entity e) {
        Location l = e.getLocation();
        return new BlockPos(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    private static boolean foreign(Entity e) {
        return e.getPersistentDataContainer().getKeys().stream().anyMatch(k -> !k.equals(Absorbed.MERGED));
    }

    @Override public List<Loose> items(BlockPos center, int radius) {
        return around(center, radius, Item.class).filter(i -> !i.getItemStack().isEmpty())
                .map(i -> new Loose(i.getUniqueId(), at(i), i.getItemStack(), i.getPickupDelay(), i.getTicksLived(), owner(i),
                        i.getThrower(), i.canMobPickup(), i.isUnlimitedLifetime() || foreign(i))).toList();
    }

    private static UUID owner(Item i) {
        if (i.getOwner() != null || !i.hasMetadata(GRIEF_PREVENTION)) return i.getOwner();
        return i.getMetadata(GRIEF_PREVENTION).stream().map(m -> m.value()).filter(UUID.class::isInstance).map(UUID.class::cast)
                .findFirst().orElse(null);
    }

    @Override public List<Orb> orbs(BlockPos center, int radius) {
        return around(center, radius, ExperienceOrb.class)
                .map(o -> new Orb(o.getUniqueId(), at(o), (long) o.getExperience() * o.getCount(), foreign(o))).toList();
    }

    @Override public List<UUID> take(UUID entity) {
        Entity e = Bukkit.getEntity(entity);
        if (e == null || !e.isValid()) return List.of();
        List<UUID> all = Absorbed.of(e);
        e.remove();
        return all;
    }
}
