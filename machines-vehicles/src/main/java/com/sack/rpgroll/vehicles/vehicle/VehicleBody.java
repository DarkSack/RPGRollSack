package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Part;
import com.sack.rpgroll.vehicles.def.SlotDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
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

    /** @param slot dónde va montada; null = la propia carrocería */
    private record Piece(ItemDisplay entity, Part part, SlotDef slot, double x, double y, double z, float scale, boolean turns) {}

    private final Vehicle v;
    private final Entity root;
    private final List<Piece> pieces = new ArrayList<>();
    private double seenY;
    private float pitch, drill, radar;
    private double rolled;
    private int age;
    /** El brazo: hacia dónde mira respecto al vehículo, en grados, y dónde tiene la punta en su plano. */
    private double swing, armR, armH, curl;
    private boolean aimed, armMoved = true;
    private ArmMath.Pose arm;
    private String lamps = "", brakes = "";

    VehicleBody(Vehicle v, World w) {
        this.v = v;
        seenY = v.y;
        root = w.spawn(new Location(w, v.x, v.y + v.def.seat(), v.z), ItemDisplay.class, d -> {
            tag(d);
            d.setTeleportDuration(SMOOTH);
        });
        // Van montadas a la altura del asiento: una caja hacia arriba y otra, de alto negativo, hasta el suelo
        box(w, v.def.height() + .15 - v.def.seat());
        box(w, -v.def.seat());
        dress();
    }

    /** Donde se hace clic para montar, abrir o recoger. */
    private void box(World w, double height) {
        root.addPassenger(w.spawn(new Location(w, v.x, v.y, v.z), Interaction.class, i -> {
            tag(i);
            i.setInteractionWidth((float) v.def.width() + .75f);
            i.setInteractionHeight((float) height);
            i.setResponsive(true);
        }));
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
        lamps = brakes = "";
        bend();
        v.def.body().forEach(p -> add(p, null, p.x(), p.y(), p.z(), 1, v.def.turret() && !p.fixed()));
        for (SlotType type : SlotType.values()) {
            ModuleDef m = v.module(type);
            SlotDef at = v.def.slots().get(type);
            if (m == null || at == null) continue;
            boolean turns = v.def.turret() && type != SlotType.MOTION;
            for (Part p : m.parts()) {
                if (p.spin() == Part.Spin.WHEEL && !at.axles().isEmpty()) {
                    for (double axle : at.axles()) add(p, at, p.x() * at.scale(), p.y() * at.scale(), axle + p.z() * at.scale(), at.scale(), turns);
                } else {
                    add(p, at, p.x() * at.scale(), p.y() * at.scale(), p.z() * at.scale(), at.scale(), turns);
                }
            }
        }
    }

    private void add(Part part, SlotDef slot, double x, double y, double z, double scale, boolean turns) {
        ItemDisplay e = root.getWorld().spawn(root.getLocation(), ItemDisplay.class, d -> {
            tag(d);
            d.setItemStack(model(part.model()));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(SMOOTH);
            d.setViewRange(1.5f);
            d.setRotation(v.yaw, pitch);
        });
        Piece p = new Piece(e, part, slot, x, y, z, (float) (scale * part.scale()), turns);
        e.setTransformation(pose(p));
        root.addPassenger(e);
        pieces.add(p);
    }

    /** Dónde y cómo va una pieza ahora mismo, respecto a la raíz. */
    private Transformation pose(Piece p) {
        Vector3f at = new Vector3f((float) p.x(), (float) p.y(), (float) p.z()), size = new Vector3f(p.scale());
        Quaternionf q = new Quaternionf();
        SlotDef slot = p.slot();
        Part.Spin spin = p.part().spin();
        if (spin.arm() && arm != null) {
            slot = v.def.slots().get(v.armSlot());
            if (!v.def.turret()) q.rotateY(-rad(swing));
            Vector3f joint = switch (spin) {
                case STICK -> new Vector3f(0, (float) arm.elbowH(), (float) arm.elbowR());
                case BUCKET -> new Vector3f(0, (float) arm.tipH(), (float) arm.tipR());
                default -> new Vector3f();
            };
            q.transform(joint);
            q.rotateX((float) -switch (spin) {
                case BOOM -> arm.boom();
                case STICK -> arm.stick();
                default -> arm.stick() - .9 + curl;
            });
            Work w = v.module(v.armSlot()).work();
            if (spin == Part.Spin.STICK && w.cable()) { // el cable se estira
                float stretch = (float) (arm.stickLength() / (w.stick() * slot.scale()));
                size.z *= stretch;
                at.z *= stretch;
            }
            q.transform(at).add(joint);
        } else if (slot != null && slot.yaw() != 0) {
            q.rotateY(-rad(slot.yaw()));
            q.transform(at);
        }
        if (slot != null) at.add((float) slot.x(), (float) slot.y(), (float) slot.z());
        if (p.turns()) {
            Quaternionf house = new Quaternionf().rotateY(-rad(swing));
            house.transform(at);
            q.premul(house);
        }
        switch (spin) {
            case WHEEL -> q.rotateX((float) (rolled / (p.part().radius() * p.scale()) % (Math.PI * 2)));
            case DRILL -> q.rotateZ(drill);
            case FAN -> q.rotateZ(radar * 3);
            case RADAR -> q.rotateY(radar);
            default -> { }
        }
        return new Transformation(at.sub(0, (float) v.def.seat(), 0), q.mul(flip()), size, new Quaternionf());
    }

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    /** Recalcula los ángulos del brazo para donde tiene la punta. */
    private void bend() {
        SlotType at = v.armSlot();
        if (at == null) {
            arm = null;
            return;
        }
        Work w = v.module(at).work();
        double k = v.def.slots().get(at).scale(), boom = w.boom() * k, stick = w.stick() * k;
        if (arm == null) {
            armR = .6 * boom + .25 * stick;
            armH = w.cable() ? 0 : .15 * boom;
            swing = v.def.turret() ? 0 : v.def.slots().get(at).yaw();
        }
        arm = w.cable() ? ArmMath.cable(boom, armR, armH) : ArmMath.reach(boom, stick, armR, armH);
        armMoved = true;
    }

    /** Las palancas empiezan donde está el brazo. */
    void grab() {
        v.leverTurn = swing;
        v.leverR = armR;
    }

    /** Dónde está ahora la punta del brazo. */
    Location tip() {
        SlotDef slot = v.def.slots().get(v.armSlot());
        double turned = Math.toRadians(v.yaw + swing), foot = v.def.turret() ? turned : Math.toRadians(v.yaw);
        return new Location(root.getWorld(), v.x + Math.cos(foot) * slot.x() - Math.sin(foot) * slot.z() - Math.sin(turned) * arm.tipR(),
                v.y + slot.y() + arm.tipH(), v.z + Math.sin(foot) * slot.x() + Math.cos(foot) * slot.z() + Math.cos(turned) * arm.tipR());
    }

    /** Si la punta ya está donde apunta el piloto. */
    boolean aimed() { return aimed; }

    /** Lleva el brazo hacia {@code v.aim}, o lo pliega. */
    private void swing(boolean digging) {
        SlotType type = v.armSlot();
        if (type == null) {
            if (arm != null) arm = null;
            aimed = false;
            return;
        }
        if (arm == null) bend();
        SlotDef slot = v.def.slots().get(type);
        Work w = v.module(type).work();
        double boom = w.boom() * slot.scale(), stick = w.stick() * slot.scale();
        double rest = v.def.turret() ? 0 : slot.yaw(), to = rest, r = .6 * boom + .25 * stick, h = w.cable() ? 0 : .15 * boom;
        if (v.aim != null) {
            double dx = v.aim.getX() + .5 - v.x, dz = v.aim.getZ() + .5 - v.z;
            h = v.aim.getY() + .8 - v.y - slot.y();
            if (v.def.turret()) {
                double far = Math.hypot(dx, dz);
                to = ArmMath.turret(Math.toDegrees(Math.atan2(-dx, dz)), slot.x(), far) - v.yaw;
                r = Math.sqrt(Math.max(.01, far * far - slot.x() * slot.x())) - slot.z();
            } else {
                double y = Math.toRadians(v.yaw);
                dx -= slot.x() * Math.cos(y) - slot.z() * Math.sin(y);
                dz -= slot.x() * Math.sin(y) + slot.z() * Math.cos(y);
                r = Math.hypot(dx, dz);
                double side = ArmMath.off(rest, Math.toDegrees(Math.atan2(-dx, dz)) - v.yaw);
                to = rest + Math.clamp(side, -85, 85);
            }
        } else if (v.levers) {
            to = v.leverTurn;
            r = v.leverR;
            h = v.leverH - slot.y();
        } else if (v.speed == 0) {
            to = swing; // parado, la cabina se queda donde estaba
        }
        double turn = ArmMath.off(swing, to), nr = armR + (r - armR) * .2, nh = armH + (h - armH) * .2, ns = swing + Math.clamp(turn, -6, 6);
        aimed = v.aim != null && Math.abs(turn) < 12 && Math.abs(r - nr) + Math.abs(h - nh) < 1.5;
        double nc = digging ? .5 * Math.sin(age * .35) : 0;
        if (Math.abs(ns - swing) + Math.abs(nr - armR) + Math.abs(nh - armH) + Math.abs(nc - curl) < .01) return;
        swing = ns;
        armR = nr;
        armH = nh;
        curl = nc;
        bend();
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

    /**
     * @param working la herramienta está en marcha
     * @param live    hay alguien a los mandos
     */
    void animate(double moved, boolean working, boolean live) {
        age++;
        rolled += moved;
        swing(working && v.status.equals("digging"));
        boolean roll = Math.abs(moved) > .002 && age % 2 == 0, slow = age % 4 == 0;
        if (working && slow) drill = (drill + 2.2f) % (float) (Math.PI * 2);
        if (live && slow) radar = (radar + .35f) % (float) (Math.PI * 2);
        String on = v.lit ? "_on" : "", brake = v.braking ? "_brake" : on;
        boolean lampsChanged = !on.equals(lamps), brakesChanged = !brake.equals(brakes), bent = armMoved && age % 2 == 0;
        lamps = on;
        brakes = brake;
        for (Piece p : pieces) {
            Part.Spin spin = p.part().spin();
            switch (spin) {
                case TRACK -> { if (roll) show(p, age % 4 == 0 ? "" : "_on"); }
                case CHAIN -> { if (working && age % 2 == 0) show(p, age % 4 == 0 ? "" : "_on"); }
                case LIGHT -> { if (lampsChanged) show(p, on); }
                case BRAKE -> { if (brakesChanged) show(p, brake); }
                default -> { }
            }
            if (bent && (p.turns() || spin.arm()) || roll && spin == Part.Spin.WHEEL) glide(p, 2);
            else if (slow && (working && spin == Part.Spin.DRILL || live && (spin == Part.Spin.FAN || spin == Part.Spin.RADAR))) glide(p, 4);
        }
        if (bent) armMoved = false;
    }

    private static void show(Piece p, String suffix) {
        p.entity().setItemStack(model(p.part().model() + suffix));
    }

    private void glide(Piece p, int ticks) {
        p.entity().setInterpolationDelay(0);
        p.entity().setInterpolationDuration(ticks);
        p.entity().setTransformation(pose(p));
    }
}
