package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.multiblock.Body;
import com.sack.rpgroll.utilities.multiblock.Multiblocks;
import com.sack.rpgroll.utilities.multiblock.Pattern;
import com.sack.rpgroll.utilities.world.Front;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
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
    // Por clave y no con DataComponentTypes: así se puede probar sin servidor.
    private static final NamespacedKey CUSTOM_MODEL_DATA = NamespacedKey.minecraft("custom_model_data");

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
            e.setTransformation(shape(d));
            turn(d, e);
            if (d.type.carrier() == Material.TARGET) e.setBrightness(new Display.Brightness(0, 15)); // opaco: dentro no hay luz
            e.getPersistentDataContainer().set(DEVICE, PersistentDataType.STRING, d.id.toString());
        });
    }

    /** Nuevo modelo por estado; conserva los flags de {@code custom_model_data} (los brazos de un cable). */
    public void update(Device d) {
        find(d).forEach(e -> show(d, e));
    }

    private void show(Device d, ItemDisplay e) {
        ItemStack item = item(d);
        item.copyDataFrom(e.getItemStack(), t -> CUSTOM_MODEL_DATA.equals(t.getKey()));
        e.setItemStack(item);
        if (Body.of(d.type) != null) e.setTransformation(shape(d));
        turn(d, e);
    }

    /**
     * El tamaño y el sitio del modelo. El de un conjunto ocupa tres bloques en la caja de un modelo de ítem: se agranda
     * hasta la medida mayor y se lleva al centro del cuerpo. La entidad mira hacia el fondo, así que +z es el fondo y −x, la
     * derecha de quien mira el frente. Sin ancho ni alto, el cliente nunca lo descarta al mirar un extremo.
     */
    static Transformation shape(Device d) {
        float s = d.type.displayScale();
        Vector3f move = new Vector3f();
        if (d.type instanceof MachineType m && m.big() && d.data(Multiblocks.WHOLE) != null) {
            Pattern p = m.body().pattern();
            s *= Math.max(p.width(), Math.max(p.height(), p.depth())) / 3f;
            float right = (p.width() - 1) / 2f - p.left();
            move.set(right == 0 ? 0 : -right, (p.height() - 1) / 2f, (p.depth() - 1) / 2f);
        }
        return new Transformation(move, new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f());
    }

    private static void turn(Device d, ItemDisplay e) {
        if (Front.has(d.type)) {
            int face = Front.face(d);
            e.setRotation(Front.yaw(face), Front.pitch(face));
        }
    }

    /** Los flags de {@code custom_model_data} del ítem de sus displays (los brazos de un cable); false si no hay ninguno. */
    public boolean flags(Device d, List<Boolean> flags) {
        ItemStack item = item(d);
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFlags(flags).build());
        List<ItemDisplay> found = find(d);
        found.forEach(e -> e.setItemStack(item));
        return !found.isEmpty();
    }

    public void remove(Device d) {
        find(d).forEach(Entity::remove);
    }

    /** Los displays del dispositivo en su chunk, por PDC y por la posición de su bloque. */
    public List<ItemDisplay> find(Device d) {
        World w = worlds.apply(d.pos.world());
        List<ItemDisplay> out = new ArrayList<>();
        for (Entity e : w.getChunkAt(d.pos.x() >> 4, d.pos.z() >> 4).getEntities()) {
            // La posición antes que el PDC: descarta casi todas las entidades del chunk sin leer su PDC. Y el id puede
            // repetirse en otra posición del mismo chunk (el dispositivo vivo tras una rotura).
            if (e instanceof ItemDisplay id && at(e.getLocation(), d.pos)
                    && d.id.toString().equals(e.getPersistentDataContainer().get(DEVICE, PersistentDataType.STRING))) {
                out.add(id);
            }
        }
        return out;
    }

    private static boolean at(Location l, BlockPos p) {
        return l.getBlockX() == p.x() && l.getBlockY() == p.y() && l.getBlockZ() == p.z();
    }

    /** Borra los sobrantes y crea el que falte; una pieza montada no lleva ninguno. */
    public void ensureOne(Device d) {
        List<ItemDisplay> found = find(d);
        if (d.data(Multiblocks.OF) != null) {
            found.forEach(Entity::remove);
            return;
        }
        if (found.isEmpty()) {
            spawn(d);
            return;
        }
        found.stream().skip(1).forEach(Entity::remove);
        if (hasStateModels(d)) { // pudo descargarse antes de redibujar; los cables no tienen y no pagan nada
            show(d, found.getFirst());
        }
    }

    private static boolean hasStateModels(Device d) {
        for (DeviceState s : DeviceState.values()) {
            if (d.type.model(s) != null) {
                return true;
            }
        }
        return false;
    }

    /** El que le toca ahora. */
    static String modelKey(Device d) {
        return Body.of(d.type) != null ? ((MachineType) d.type).shown(d) : modelKey(d.type, d.state == null ? DeviceState.OFF : d.state);
    }

    /** El modelo de ese estado, o el del ítem; sin namespace, el nuestro. */
    static String modelKey(DeviceType type, DeviceState s) {
        String m = type.model(s);
        return m == null ? type.itemModel() : m.contains(":") ? m : NAMESPACE + ":" + m;
    }

    ItemStack item(Device d) {
        ItemStack item = new ItemStack(d.type.carrier());
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(modelKey(d)));
        item.setItemMeta(meta);
        return item;
    }
}
