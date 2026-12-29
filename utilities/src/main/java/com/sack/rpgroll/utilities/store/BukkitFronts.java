package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Front;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Un ItemDisplay y un TextDisplay por compartimento (los discos de una unidad van sin cifra), delante del frente: están en el bloque de aire y toman su luz. No se guardan
 * con el mundo; al cargar el cajón se ponen otra vez.
 */
public final class BukkitFronts implements DrawerFronts.Canvas {
    /** Del centro del bloque al frente, y un poco más para que no parpadee. */
    private static final double OUT = 0.505;
    /** A cuántos bloques se ven: 64 por esto. */
    private static final float RANGE = 0.25f;
    private static final BlockFace[] FACES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};

    private record Panel(ItemDisplay item, TextDisplay text) {}

    /** Dónde va un compartimento en el frente, desde su centro, y su tamaño. */
    private record Place(double right, double up, float size) {}

    private final Supplier<Locale> locale;
    private final Map<UUID, List<Panel>> panels = new HashMap<>();

    public BukkitFronts(Supplier<Locale> locale) {
        this.locale = locale;
    }

    private static List<Place> places(int bins) {
        if (bins == DriveType.DISKS) return IntStream.range(0, bins) // sus huecos: utilities-storage/art/discos.py
                .mapToObj(i -> new Place((i % 4 - 1.5) * 0.2, i < 4 ? 0.206 : -0.169, 0.33f)).toList();
        if (bins == 3) return List.of(new Place(0, 0.26, 0.26f), new Place(-0.22, -0.2, 0.22f), new Place(0.22, -0.2, 0.22f));
        return bins == 1 ? List.of(new Place(0, 0.06, 0.45f))
                : List.of(new Place(-0.22, 0.26, 0.24f), new Place(0.22, 0.26, 0.24f), new Place(-0.22, -0.2, 0.24f), new Place(0.22, -0.2, 0.24f));
    }

    @Override public void draw(Device d) {
        List<Panel> has = panels.computeIfAbsent(d.id, id -> spawn(d));
        Fronted type = (Fronted) d.type;
        for (int i = 0; i < has.size(); i++) {
            ItemStack item = type.shown(d, i);
            has.get(i).item().setItemStack(item);
            if (has.get(i).text() == null) continue;
            long n = type.number(d, i);
            has.get(i).text().text(item.isEmpty() || n < 0 ? Component.empty() : Component.text(DrawerFronts.amount(n, locale.get())));
        }
    }

    private List<Panel> spawn(Device d) {
        World w = Bukkit.getWorld(d.pos.world());
        int face = Front.face(d);
        BlockFace f = FACES[face];
        BlockFace right = switch (f) { // la derecha de quien lo mira
            case NORTH -> BlockFace.WEST;
            case SOUTH -> BlockFace.EAST;
            case EAST -> BlockFace.NORTH;
            default -> BlockFace.SOUTH;
        };
        List<Panel> out = new ArrayList<>();
        Fronted type = (Fronted) d.type;
        for (Place p : places(type.panels(d))) {
            Location at = new Location(w, d.pos.x() + 0.5 + f.getModX() * OUT + right.getModX() * p.right(), d.pos.y() + 0.5 + p.up(),
                    d.pos.z() + 0.5 + f.getModZ() * OUT + right.getModZ() * p.right(), Front.yaw(face), 0);
            ItemDisplay item = w.spawn(at, ItemDisplay.class, e -> {
                common(e, new Vector3f(p.size(), p.size(), 0.01f));
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            });
            if (type.panels(d) == DriveType.DISKS) {
                out.add(new Panel(item, null));
                continue;
            }
            Location below = at.clone().subtract(0, p.size() * 0.5 + p.size() * 0.55, 0); // el texto crece hacia arriba desde su sitio
            below.setYaw(Front.yaw(face) + 180); // un texto mira al revés que un ítem
            TextDisplay text = w.spawn(below, TextDisplay.class, e -> {
                common(e, new Vector3f(p.size() * 1.3f));
                e.setBackgroundColor(Color.fromARGB(0));
                e.setShadowed(true);
            });
            out.add(new Panel(item, text));
        }
        return out;
    }

    private static void common(Display e, Vector3f scale) {
        e.setPersistent(false);
        e.setViewRange(RANGE);
        e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), scale, new AxisAngle4f()));
    }

    @Override public void erase(Device d) {
        List<Panel> has = panels.remove(d.id);
        if (has != null) for (Panel p : has) {
            p.item().remove();
            if (p.text() != null) p.text().remove();
        }
    }
}
