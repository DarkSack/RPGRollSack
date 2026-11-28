package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** El modelo de un dispositivo: un ItemDisplay persistente con el id en su PDC. Solo el hilo principal. */
public class DeviceDisplays {
    private static final String NAMESPACE = "rpgroll_utilities";
    private static final NamespacedKey DEVICE = new NamespacedKey(NAMESPACE, "device");

    private final Function<String, World> worlds;

    public DeviceDisplays(Function<String, World> worlds) {
        this.worlds = worlds;
    }

    public ItemDisplay spawn(Device d) {
        World w = worlds.apply(d.pos.world());
        Location center = new Location(w, d.pos.x() + 0.5, d.pos.y() + 0.5, d.pos.z() + 0.5);
        return w.spawn(center, ItemDisplay.class, e -> {
            e.setPersistent(true);
            e.setItemStack(item(d));
            // 1.002: un pelo más grande que el bloque, para que no parpadee contra el portador.
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(1.002f, 1.002f, 1.002f), new AxisAngle4f()));
            e.getPersistentDataContainer().set(DEVICE, PersistentDataType.STRING, d.id.toString());
        });
    }

    public void update(Device d) {
        find(d).forEach(e -> e.setItemStack(item(d)));
    }

    public void remove(Device d) {
        find(d).forEach(Entity::remove);
    }

    /** Los displays del dispositivo en su chunk, por PDC y por la posición de su bloque. */
    public List<ItemDisplay> find(Device d) {
        World w = worlds.apply(d.pos.world());
        List<ItemDisplay> out = new ArrayList<>();
        for (Entity e : w.getChunkAt(d.pos.x() >> 4, d.pos.z() >> 4).getEntities()) {
            if (e instanceof ItemDisplay id
                    && d.id.toString().equals(e.getPersistentDataContainer().get(DEVICE, PersistentDataType.STRING))
                    // El id puede repetirse en otra posición del mismo chunk (el dispositivo vivo tras una rotura).
                    && e.getLocation().getBlockX() == d.pos.x() && e.getLocation().getBlockY() == d.pos.y()
                    && e.getLocation().getBlockZ() == d.pos.z()) {
                out.add(id);
            }
        }
        return out;
    }

    /** Borra los sobrantes y crea el que falte. */
    public void ensureOne(Device d) {
        List<ItemDisplay> found = find(d);
        if (found.isEmpty()) {
            spawn(d);
            return;
        }
        found.stream().skip(1).forEach(Entity::remove);
    }

    private static ItemStack item(Device d) {
        ItemStack item = new ItemStack(d.type.carrier());
        ItemMeta meta = item.getItemMeta();
        String m = d.type.model(d.state == null ? DeviceState.OFF : d.state);
        String key = m == null ? NAMESPACE + ":" + d.type.id() : m.contains(":") ? m : NAMESPACE + ":" + m;
        meta.setItemModel(NamespacedKey.fromString(key));
        item.setItemMeta(meta);
        return item;
    }
}
