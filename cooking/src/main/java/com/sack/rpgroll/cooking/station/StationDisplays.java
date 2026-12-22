package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.CookingItems;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/** El modelo de cada estación: un ItemDisplay marcado, en el centro de su bloque. */
public class StationDisplays {

    private static final NamespacedKey MARK = new NamespacedKey(CookingItems.NAMESPACE, "station_display");
    /** Un pelo más grande que el bloque, para que la rejilla no asome. */
    private static final float SCALE = 1.002f;

    private final BiFunction<String, Boolean, ItemStack> look;

    /** @param look el ítem que se ve, por estación y si está encendida */
    public StationDisplays(BiFunction<String, Boolean, ItemStack> look) {
        this.look = look;
    }

    /** Crea el modelo si falta y lo pone según esté encendida o no. */
    public void show(Station station) {
        ItemStack item = look.apply(station.state().kind().id(), station.lit());
        List<ItemDisplay> found = find(station.block(), List.of(station.block().getChunk().getEntities()));
        if (!found.isEmpty()) {
            found.forEach(d -> d.setItemStack(item));
            return;
        }
        Block b = station.block();
        Location center = new Location(b.getWorld(), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, station.facing() * 90f, 0);
        b.getWorld().spawn(center, ItemDisplay.class, d -> {
            d.setPersistent(true);
            d.setItemStack(item);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(SCALE, SCALE, SCALE),
                    new AxisAngle4f()));
            d.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
        });
    }

    public void remove(Station station) {
        find(station.block(), List.of(station.block().getChunk().getEntities())).forEach(Entity::remove);
    }

    /** Con las entidades del chunk ya cargadas: borra los modelos sin estación y los repetidos, y repone los que falten. */
    public void reconcile(Collection<? extends Entity> entities, Collection<Station> stations, Function<Block, Optional<Station>> at) {
        Set<Block> seen = new HashSet<>();
        for (Entity entity : entities) {
            if (marked(entity)) {
                Block block = entity.getLocation().getBlock();
                if (at.apply(block).isEmpty() || !seen.add(block)) {
                    entity.remove();
                }
            }
        }
        stations.stream().filter(s -> !s.locked()).forEach(this::show);
    }

    private static List<ItemDisplay> find(Block block, List<Entity> entities) {
        return entities.stream().filter(e -> marked(e) && e.isValid() && e.getLocation().getBlock().equals(block))
                .map(ItemDisplay.class::cast).toList();
    }

    private static boolean marked(Entity entity) {
        return entity instanceof ItemDisplay && entity.getPersistentDataContainer().has(MARK, PersistentDataType.BOOLEAN);
    }
}
