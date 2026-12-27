package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.Absorbed;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** {@link ZoneWorld} de verdad. */
public final class BukkitZoneWorld extends BukkitWorldAccess implements ZoneWorld {
    /** @param signal si a esa pieza le llega una señal por un cable de señales */
    public BukkitZoneWorld(Predicate<BlockPos> signal) {
        super(signal);
    }

    /** Donde GriefPrevention apunta de quién es lo que soltó alguien al morir. */
    private static final String GRIEF_PREVENTION = "GP_ITEMOWNER";

    /** Datos que no hacen especial a una entidad: los nuestros y los que RPGRoll-Mobs pone en cualquier animal del juego. */
    private static final Set<NamespacedKey> HARMLESS = Set.of(Absorbed.MERGED, mobs("random-size"), mobs("random-size-damage"),
            mobs("healthbar_name"), mobs("healthbar_visible"), mobs("difficulty"));
    private static final int LOVE = 600;
    /** Lo que comen los animales, de las etiquetas del juego ({@code #minecraft:cow_food} y las demás). */
    private Set<Material> foods;

    private static NamespacedKey mobs(String key) { return new NamespacedKey("rpgroll-mobs", key); }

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
        return e.getPersistentDataContainer().getKeys().stream().anyMatch(k -> !HARMLESS.contains(k));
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

    @Override public List<Animal> animals(BlockPos center, int radius) {
        // La cría con la edad fijada también es «no tocar»: alguien la quiere pequeña
        return around(center, radius, Animals.class).map(a -> new Animal(a.getUniqueId(), at(a), a.getType().name(), a.getAge(),
                a.canBreed() && !a.isLoveMode(), foreign(a) || a.getAge() < 0 && a.getAgeLock()
                        || a instanceof Tameable t && !t.isTamed())).toList();
    }

    @Override public boolean food(String material) {
        if (foods == null) {
            foods = new HashSet<>();
            for (Tag<Material> t : Bukkit.getTags(Tag.REGISTRY_ITEMS, Material.class)) {
                if (t.getKey().getKey().endsWith("_food")) foods.addAll(t.getValues());
            }
        }
        return foods.contains(Material.getMaterial(material));
    }

    @Override public boolean eats(UUID animal, ItemStack food) {
        return Bukkit.getEntity(animal) instanceof Animals a && a.isBreedItem(food);
    }

    @Override public boolean love(UUID animal, UUID owner) {
        if (!(Bukkit.getEntity(animal) instanceof Animals a)) return false;
        EntityEnterLoveModeEvent e = new EntityEnterLoveModeEvent(a, Bukkit.getPlayer(owner), LOVE);
        if (!e.callEvent()) return false;
        a.setLoveModeTicks(e.getTicksInLove());
        a.setBreedCause(owner);
        a.playEffect(EntityEffect.LOVE_HEARTS);
        return true;
    }

    @Override public void grow(UUID animal) {
        if (Bukkit.getEntity(animal) instanceof Animals a && a.getAge() < 0) a.setAge(a.getAge() - a.getAge() / 10);
    }

    @Override public int count(Counted what, BlockPos center, int radius, UUID owner) {
        Player viewer = Bukkit.getPlayer(owner);
        return (int) switch (what) {
            case PLAYERS -> around(center, radius, Player.class).filter(p -> p.getGameMode() != GameMode.SPECTATOR
                    && !p.hasMetadata("NPC") && viewer != null && viewer.canSee(p)).count();
            case MONSTERS -> around(center, radius, Enemy.class).count();
            case ANIMALS -> around(center, radius, Animals.class).count();
            case ITEMS -> around(center, radius, Item.class).count();
        };
    }

    @Override public int power(BlockPos p) {
        return block(p).getBlockData() instanceof AnaloguePowerable a ? a.getPower() : 0;
    }

    @Override public void power(BlockPos p, int level) {
        Block b = block(p);
        if (b.getType() != Material.TARGET || !(b.getBlockData() instanceof AnaloguePowerable a)) return;
        a.setPower(level);
        b.setBlockData(a, true);
    }
}
