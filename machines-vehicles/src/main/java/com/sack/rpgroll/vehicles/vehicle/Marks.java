package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.MarkMath;
import com.sack.rpgroll.vehicles.drive.Roads;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Lo pintado en la carretera: piezas planas que se guardan con el mundo y se van con el suelo que las sostiene. */
public final class Marks {
    private static final NamespacedKey TAG = new NamespacedKey("rpgroll_vehicles", "mark");
    /** Lo más largo de una sola pieza. */
    public static final int LONGEST = 16;

    public enum Line { SOLID, DASH, DOUBLE }

    /** Las de rodillo: ancho y largo en bloques, y los tintes que gastan. */
    public enum Stamp {
        ARROW(1, 3, 1), LEFT(1, 3, 1), RIGHT(1, 3, 1), SPLIT(1, 3, 1), CROSSING(3, 3, 3), STOP(3, 1, 1), PARKING(3, 5, 2);

        public final int width, length, dye;

        Stamp(int width, int length, int dye) {
            this.width = width;
            this.length = length;
            this.dye = dye;
        }
    }

    public enum Paint {
        WHITE(0xF0F0EC, Material.WHITE_DYE), YELLOW(0xF2B91C, Material.YELLOW_DYE), BLUE(0x2F7FD6, Material.BLUE_DYE);

        public final int rgb;
        public final Material dye;

        Paint(int rgb, Material dye) {
            this.rgb = rgb;
            this.dye = dye;
        }
    }

    /** Una pieza ya puesta. x, z: su principio; en las de rodillo, su centro. */
    private record Mark(ItemDisplay entity, String kind, int rgb, double length, Stamp stamp) {
        double y() { return entity.getY(); }
        float yaw() { return entity.getYaw(); }
        double x() { return entity.getX() + (stamp == null ? Math.sin(Math.toRadians(yaw())) * length / 2 : 0); }
        double z() { return entity.getZ() - (stamp == null ? Math.cos(Math.toRadians(yaw())) * length / 2 : 0); }
    }

    private final Roads roads;
    private final int perChunk;

    public Marks(Roads roads, int perChunk) {
        this.roads = roads;
        this.perChunk = perChunk;
    }

    /** A qué altura queda lo que se pinte sobre ese bloque; NaN si no es carretera o tiene algo encima. */
    public double surface(Block b) {
        if (!roads.floors().containsKey(b.getType())) return Double.NaN;
        double top = b.getCollisionShape().getBoundingBoxes().stream().mapToDouble(BoundingBox::getMaxY).max().orElse(Double.NaN);
        return !Groundwork.open(b.getRelative(BlockFace.UP)) ? Double.NaN : b.getY() + top;
    }

    boolean full(Block b) {
        int n = 0;
        for (Entity e : b.getChunk().getEntities()) if (e.getPersistentDataContainer().has(TAG)) n++;
        return n >= perChunk;
    }

    /** Pone una raya que empieza ahí. */
    ItemDisplay line(World w, double x, double y, double z, float yaw, double length, Line kind, int rgb) {
        return put(w, x, y, z, yaw, length, kind.name(), rgb);
    }

    private static ItemDisplay put(World w, double x, double y, double z, float yaw, double length, String kind, int rgb) {
        return w.spawn(middle(w, x, y, z, yaw, length), ItemDisplay.class, d -> {
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(2);
            shape(d, kind, rgb, length);
        });
    }

    /** Alarga una raya que se está pintando. */
    static void stretch(ItemDisplay d, double x, double z, float yaw, double length, Line kind, int rgb) {
        d.teleport(middle(d.getWorld(), x, d.getY(), z, yaw, length));
        shape(d, kind.name(), rgb, length);
    }

    private static Location middle(World w, double x, double y, double z, float yaw, double length) {
        double rad = Math.toRadians(yaw);
        return new Location(w, x - Math.sin(rad) * length / 2, y, z + Math.cos(rad) * length / 2, yaw, 0);
    }

    private static void shape(ItemDisplay d, String kind, int rgb, double length) {
        Stamp stamp = stamp(kind);
        String name = kind.toLowerCase(Locale.ROOT);
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> {
            // Las discontinuas vienen de una a cuatro rayas: así, al estirarlas, todas miden casi lo mismo
            m.setItemModel(new NamespacedKey("rpgroll_vehicles", "mark/" + name + (kind.equals(Line.DASH.name()) ? "_" + Math.clamp(Math.round(length / 4), 1, 4) : "")));
            var data = m.getCustomModelDataComponent();
            data.setColors(List.of(Color.fromRGB(rgb)));
            m.setCustomModelDataComponent(data);
        });
        d.setItemStack(i);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.PI), new Vector3f(stamp == null ? 1 : stamp.width, 1, (float) length), new Quaternionf()));
        d.getPersistentDataContainer().set(TAG, PersistentDataType.STRING, kind + ";" + rgb + ";" + length);
    }

    private static Stamp stamp(String kind) {
        for (Stamp s : Stamp.values()) if (s.name().equals(kind)) return s;
        return null;
    }

    private static Mark read(Entity e) {
        String s = e instanceof ItemDisplay ? e.getPersistentDataContainer().get(TAG, PersistentDataType.STRING) : null;
        if (s == null) return null;
        String[] a = s.split(";");
        return new Mark((ItemDisplay) e, a[0], Integer.parseInt(a[1]), Double.parseDouble(a[2]), stamp(a[0]));
    }

    private static List<Mark> near(World w, double x, double y, double z) {
        double far = LONGEST / 2.0 + 1;
        List<Mark> out = new ArrayList<>();
        for (Entity e : w.getNearbyEntities(new Location(w, x, y, z), far, 1.5, far, ItemDisplay.class::isInstance)) {
            Mark m = read(e);
            if (m != null) out.add(m);
        }
        return out;
    }

    /** Si ahí ya hay una raya en esa dirección que no sea la que se está pintando. */
    boolean painted(World w, double x, double y, double z, float yaw, Entity own) {
        return near(w, x, y, z).stream().anyMatch(m -> m.stamp == null && !m.entity.equals(own) && Math.abs(m.y() - y) < .1
                && MarkMath.along(m.x(), m.z(), m.yaw(), m.length, x, z, yaw));
    }

    /** Las casillas de una marca de rodillo centrada en ese bloque. */
    public static List<Block> cells(Block centre, float yaw, Stamp s) {
        boolean across = Math.abs(Math.sin(Math.toRadians(yaw))) > .5;
        int a = (across ? s.length : s.width) / 2, b = (across ? s.width : s.length) / 2;
        List<Block> out = new ArrayList<>();
        for (int x = -a; x <= a; x++) for (int z = -b; z <= b; z++) out.add(centre.getRelative(x, 0, z));
        return out;
    }

    /** Por qué no cabe ahí, o null. */
    public String refuse(Block centre, float yaw, Stamp s) {
        double y = surface(centre);
        for (Block b : cells(centre, yaw, s)) if (Double.isNaN(surface(b)) || surface(b) != y) return "roller.floor";
        return full(centre) ? "roller.too_many" : null;
    }

    /** La pone, en vez de la que hubiera igual en ese sitio. */
    public void stamp(Block centre, float yaw, Stamp s, int rgb) {
        double x = centre.getX() + .5, y = surface(centre), z = centre.getZ() + .5;
        for (Mark m : near(centre.getWorld(), x, y, z)) {
            if (m.stamp == s && Math.abs(m.entity.getX() - x) < .1 && Math.abs(m.entity.getZ() - z) < .1 && Math.abs(m.y() - y) < .1) m.entity.remove();
        }
        double back = s.length / 2.0, rad = Math.toRadians(yaw);
        put(centre.getWorld(), x + Math.sin(rad) * back, y, z - Math.cos(rad) * back, yaw, s.length, s.name(), rgb);
    }

    /** Borra lo pintado sobre ese bloque; de una raya larga, solo ese trozo. Falso si no había nada. */
    public boolean erase(Block b) {
        boolean any = false;
        for (Mark m : near(b.getWorld(), b.getX() + .5, b.getY() + 1, b.getZ() + .5)) {
            if ((int) Math.floor(m.y() - .02) != b.getY()) continue;
            if (m.stamp != null) {
                Block centre = m.entity.getLocation().getBlock();
                if (!cells(centre, m.yaw(), m.stamp).stream().allMatch(c -> c.getX() != b.getX() || c.getZ() != b.getZ())) {
                    m.entity.remove();
                    any = true;
                }
                continue;
            }
            double[] cut = MarkMath.over(m.x(), m.z(), m.yaw(), m.length, b.getX(), b.getZ());
            if (cut == null) continue;
            any = true;
            double rad = Math.toRadians(m.yaw());
            for (double[] left : MarkMath.without(m.length, cut[0], cut[1])) {
                put(b.getWorld(), m.x() - Math.sin(rad) * left[0], m.y(), m.z() + Math.cos(rad) * left[0], m.yaw(), left[1] - left[0], m.kind, m.rgb);
            }
            m.entity.remove();
        }
        return any;
    }

    /** Si ese bloque es de los que se pintan. */
    public boolean paves(Material m) { return roads.floors().containsKey(m); }

    /** Tras un cambio en ese bloque: si ya no sostiene lo pintado, lo borra. */
    public void check(Block b) {
        if (Double.isNaN(bare(b))) erase(b);
        else for (Mark m : near(b.getWorld(), b.getX() + .5, b.getY() + 1, b.getZ() + .5)) {
            if ((int) Math.floor(m.y() - .02) == b.getY() && Math.abs(bare(b) - m.y()) > .05) {
                erase(b);
                return;
            }
        }
    }

    /** Como {@link #surface}, pero con algo encima sigue valiendo: un bloque posado sobre la raya no la borra. */
    private double bare(Block b) {
        if (!paves(b.getType())) return Double.NaN;
        return b.getY() + b.getCollisionShape().getBoundingBoxes().stream().mapToDouble(BoundingBox::getMaxY).max().orElse(Double.NaN);
    }

    /** Al cargar: lo que se quedó sin suelo por una orden o por otro plugin. */
    public void loaded(Collection<Entity> entities) {
        for (Entity e : List.copyOf(entities)) {
            Mark m = read(e);
            if (m != null && !paves(e.getWorld().getType((int) Math.floor(e.getX()), (int) Math.floor(e.getY() - .02), (int) Math.floor(e.getZ())))) e.remove();
        }
    }
}
