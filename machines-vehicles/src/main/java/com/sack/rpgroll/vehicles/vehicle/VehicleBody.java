package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Part;
import com.sack.rpgroll.vehicles.def.SlotType;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Las entidades de un vehículo: una raíz que lleva como pasajeros las piezas, la caja de clic y al piloto. No se guardan con
 * el mundo; se pueden tirar y volver a crear en cualquier momento.
 */
public final class VehicleBody {
    /** Marca de todas las entidades de un vehículo. */
    public static final NamespacedKey TAG = new NamespacedKey("rpgroll_vehicles", "body");
    /** Ticks que el cliente reparte cada movimiento. */
    private static final int SMOOTH = 2;

    private record Piece(ItemDisplay entity, Part part) {}

    private final Vehicle v;
    private final Entity root;
    private final List<Piece> pieces = new ArrayList<>();
    private double seenY;
    private float pitch, wheel, drill;
    private int age;

    VehicleBody(Vehicle v, World w) {
        this.v = v;
        seenY = v.y;
        root = w.spawn(new Location(w, v.x, v.y + v.def.seat(), v.z), ItemDisplay.class, d -> {
            tag(d);
            d.setTeleportDuration(SMOOTH);
        });
        root.addPassenger(w.spawn(new Location(w, v.x, v.y, v.z), Interaction.class, i -> {
            tag(i);
            i.setInteractionWidth((float) v.def.width() + .75f);
            i.setInteractionHeight((float) v.def.height() + .15f);
            i.setResponsive(true);
        }));
        dress();
    }

    private void tag(Entity e) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(TAG, PersistentDataType.STRING, v.id.toString());
    }

    boolean valid() { return root.isValid(); }

    public Entity root() { return root; }

    public Player pilot() {
        for (Entity e : root.getPassengers()) if (e instanceof Player p) return p;
        return null;
    }

    void remove() {
        for (Entity e : List.copyOf(root.getPassengers())) {
            root.removePassenger(e);
            if (!(e instanceof Player)) e.remove();
        }
        root.remove();
    }

    /** Vuelve a poner todas las piezas según los módulos. */
    public void dress() {
        pieces.forEach(p -> p.entity().remove());
        pieces.clear();
        v.def.body().forEach(this::add);
        for (SlotType slot : SlotType.values()) {
            ModuleDef m = v.module(slot);
            if (m != null) m.parts().forEach(this::add);
        }
    }

    private void add(Part part) {
        ItemDisplay e = root.getWorld().spawn(root.getLocation(), ItemDisplay.class, d -> {
            tag(d);
            d.setItemStack(model(part.model()));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(SMOOTH);
            d.setTransformation(new Transformation(new Vector3f((float) part.x(), (float) (part.y() - v.def.seat()), (float) part.z()),
                    flip(), new Vector3f(1), new Quaternionf()));
            d.setViewRange(1.5f);
            d.setRotation(v.yaw, pitch);
        });
        root.addPassenger(e);
        pieces.add(new Piece(e, part));
    }

    private static ItemStack model(String key) {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> m.setItemModel(NamespacedKey.fromString(key)));
        return i;
    }

    /** El cliente pinta el modelo de un ItemDisplay girado media vuelta. */
    private static Quaternionf flip() {
        return new Quaternionf().rotateY((float) Math.PI);
    }

    /** Lleva las entidades a donde está el vehículo. {@code tilt} en grados. */
    void follow(float tilt) {
        seenY += (v.y - seenY) * (v.y < seenY - 1.5 ? 1 : .4);
        if (Math.abs(v.y - seenY) < .005) seenY = v.y;
        pitch += (tilt - pitch) * .3f;
        if (Math.abs(pitch - tilt) < .1) pitch = tilt;
        Location to = new Location(root.getWorld(), v.x, seenY + v.def.seat(), v.z);
        if (to.distanceSquared(root.getLocation()) > 1e-6) {
            root.teleport(to, TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
        for (Piece p : pieces) {
            ItemDisplay d = p.entity();
            if (Math.abs(d.getYaw() - v.yaw) > .05 || Math.abs(d.getPitch() - pitch) > .05) d.setRotation(v.yaw, pitch);
        }
    }

    /** Si ya se ve donde está: nada que suavizar. */
    boolean settled() {
        return seenY == v.y;
    }

    void animate(double moved, boolean drilling) {
        age++;
        boolean roll = Math.abs(moved) > .002 && age % 2 == 0, bore = drilling && age % 4 == 0;
        if (!roll && !bore) return;
        float full = (float) Math.PI * 2;
        if (roll) wheel = (float) ((wheel + moved * 2 / .35) % full);
        if (bore) drill = (drill + 2.2f) % full;
        for (Piece p : pieces) {
            switch (p.part().spin()) {
                case WHEEL -> { if (roll) spin(p.entity(), new Quaternionf().rotateX(wheel), 2); }
                case DRILL -> { if (bore) spin(p.entity(), new Quaternionf().rotateZ(drill), 4); }
                case TRACK -> { if (roll) p.entity().setItemStack(model(p.part().model() + (age % 4 == 0 ? "" : "_on"))); }
                case NONE -> { }
            }
        }
    }

    private static void spin(ItemDisplay d, Quaternionf r, int ticks) {
        Transformation t = d.getTransformation();
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(t.getTranslation(), r.mul(flip()), t.getScale(), new Quaternionf()));
    }
}
