package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.Part;
import com.sack.rpgroll.vehicles.def.SlotDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.def.Work;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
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
    private record Piece(Display entity, Part part, SlotDef slot, double x, double y, double z, float scale, boolean turns) {}

    /** Asiento más alto con el que se alcanza desde el suelo una caja montada: el cliente las busca por secciones, según dónde esté su base. */
    private static final double REACHED = 2.8;

    private final Vehicle v;
    private final Entity root;
    /** Las cajas de clic, de encima y de debajo del asiento. */
    private final Interaction above, below;
    /** Las del resto del largo, que la cabina no tapa: sueltas, de pie en el suelo. */
    private final List<Interaction> ends = new ArrayList<>();
    private final List<Double> endsAt;
    private final List<Piece> pieces = new ArrayList<>();
    /** Los asientos de los acompañantes; solo existe el que va ocupado. */
    private final Entity[] seats;
    /** Quien conduce sin verla entera, para que vea por dónde va; null si nadie. */
    private Player veiled;
    private ViewMode view = ViewMode.FULL;
    /** El borde bajo de la cabina, que solo ve él: con los ojos en su origen. */
    private static final Part RIM = new Part("rpgroll_vehicles:cab_rim", Part.Spin.RISE, 0, 0, 0, 1, 0, false);
    private static final double EYES = 1.02;
    private double seenY;
    private float pitch, drill, radar;
    private double rolled;
    private int age;
    /** El brazo: hacia dónde mira respecto al vehículo, en grados, y dónde tiene la punta en su plano. */
    private double swing, armR, armH, curl;
    private boolean aimed, armMoved = true;
    private ArmMath.Pose arm;
    private boolean reeling;
    private String lamps = "", brakes = "";
    /** La caja, de plana (0) a levantada (1), y lo llena que va la bodega. */
    private double tipped, full;

    VehicleBody(Vehicle v, World w) {
        this.v = v;
        seenY = v.y;
        seats = new Entity[v.def.seats().size()];
        root = w.spawn(seat(w), ItemDisplay.class, d -> {
            tag(d);
            d.setTeleportDuration(SMOOTH);
        });
        // Van montadas a la altura del asiento: una caja hacia arriba y otra, de alto negativo, hasta el suelo.
        // Con el asiento muy alto la de abajo va suelta, de pie en el suelo
        float cab = v.def.legs() > 0 ? 1.8f : (float) v.def.width() + .75f; // bajo un pórtico se tiene que poder trabajar
        above = box(w, cab, v.def.height() + .15 - v.def.seat());
        root.addPassenger(above);
        below = box(w, cab, high() ? v.def.seat() : -v.def.seat());
        if (!high()) root.addPassenger(below);
        endsAt = v.def.legs() > 0 ? List.of() : ends(v.def.length(), v.def.width(), v.def.seatZ(), cab);
        endsAt.forEach(z -> ends.add(box(w, (float) v.def.width(), v.def.height())));
        trail();
        dress();
    }

    /** Dónde va la raíz, que es donde se sienta el piloto. */
    private Location seat(World w) { return at(w, v.def.seatX(), v.def.seat(), v.def.seatZ()); }

    /** Ese punto del vehículo, en el mundo: a la izquierda, arriba y por delante de su centro. */
    private Location at(World w, double x, double y, double z) {
        double yaw = Math.toRadians(v.yaw), tilt = Math.toRadians(pitch), out = z * Math.cos(tilt);
        return new Location(w, v.x - Math.sin(yaw) * out + Math.cos(yaw) * x, seenY + y + v.raised - Math.sin(tilt) * z, v.z + Math.cos(yaw) * out + Math.sin(yaw) * x);
    }

    /** Sienta a ese jugador en el primer asiento de acompañante libre; falso si no queda. */
    public boolean ride(Player p) {
        for (int i = 0; i < seats.length; i++) {
            if (rider(i) != null) continue;
            if (seats[i] != null) seats[i].remove();
            VehicleDef.Seat s = v.def.seats().get(i);
            seats[i] = root.getWorld().spawn(at(root.getWorld(), s.x(), s.y(), s.z()), ItemDisplay.class, d -> {
                tag(d);
                d.setTeleportDuration(SMOOTH);
            });
            return seats[i].addPassenger(p);
        }
        return false;
    }

    private Player rider(int i) {
        if (seats[i] != null) for (Entity e : seats[i].getPassengers()) if (e instanceof Player p) return p;
        return null;
    }

    public List<Player> riders() {
        List<Player> out = new ArrayList<>();
        for (int i = 0; i < seats.length; i++) if (rider(i) != null) out.add(rider(i));
        return out;
    }

    /** Lleva los asientos con el coche; el que se queda vacío, desaparece. */
    private void carry() {
        for (int i = 0; i < seats.length; i++) {
            if (seats[i] == null) continue;
            if (rider(i) == null) {
                seats[i].remove();
                seats[i] = null;
                continue;
            }
            VehicleDef.Seat s = v.def.seats().get(i);
            seats[i].teleport(at(root.getWorld(), s.x(), s.y(), s.z()), TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
    }

    /** Donde se hace clic para montar, abrir o recoger. */
    private Interaction box(World w, float width, double height) {
        Location foot = root.getLocation();
        foot.setY(v.y);
        return w.spawn(foot, Interaction.class, i -> {
            tag(i);
            i.setInteractionWidth(width);
            i.setInteractionHeight((float) height);
            i.setResponsive(true);
        });
    }

    /** El centro, a lo largo, de cada caja que hace falta para que no queden sin clic más de 0,4 en la punta. {@code cab}: el ancho de la del asiento. */
    static List<Double> ends(double length, double width, double seat, double cab) {
        List<Double> out = new ArrayList<>();
        for (int side : new int[]{-1, 1}) {
            for (double edge = side * seat + cab / 2; length / 2 - edge > .4; edge += width) out.add(side * Math.min(edge, length / 2 - width) + side * width / 2);
        }
        return out;
    }

    /** Lleva esas cajas con el vehículo; también al girar sin moverse del sitio. */
    private void trail() {
        for (int i = 0; i < ends.size(); i++) {
            Location to = at(root.getWorld(), 0, -v.raised, endsAt.get(i));
            if (to.distanceSquared(ends.get(i).getLocation()) > 1e-6) ends.get(i).teleport(to);
        }
    }

    private void tag(Entity e) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(TAG, PersistentDataType.STRING, v.id.toString());
    }

    private boolean high() { return v.def.seat() > REACHED; }

    /** Pone la caja de abajo al pie del asiento, si va suelta. */
    private void ground() {
        if (!high()) return;
        Location foot = root.getLocation();
        foot.setY(seenY);
        below.teleport(foot);
    }

    /** Si es una de las entidades de este vehículo en las que se puede hacer clic. */
    boolean owns(Entity e) { return e.equals(root) || e.equals(below) || ends.contains(e) || root.equals(e.getVehicle()) || java.util.Arrays.asList(seats).contains(e); }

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
        for (Entity s : seats) if (s != null) {
            s.eject();
            s.remove();
        }
        above.remove(); // con la raíz ya muerta, lo que llevaba se quedó suelto
        pieces.forEach(p -> p.entity().remove());
        below.remove();
        ends.forEach(Entity::remove);
        root.remove();
    }

    /** Vuelve a poner todas las piezas según los módulos. */
    public void dress() {
        // Con los ojos dentro de la caja, el cliente le da a ella el clic y desde la plataforma no se podría picar
        above.setInteractionHeight((float) Math.min(v.platform() ? .9 : 99, v.def.height() + .15 - v.def.seat()));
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
            if (type != SlotType.TOOL || v.armSlot() == null) continue;
            int tall = Boxes.tall(v);
            for (Boxes.Held h : v.held) { // sobre las horquillas o colgando del gancho
                double y = v.forks() ? .5 : h.y() - tall + .5;
                Part p = new Part(h.type().getKey().toString(), Part.Spin.BUCKET, 0, 0, 0, 1 / at.scale(), 0, false);
                if (h.box()) add(p, at, h.x(), y, v.forks() ? .75 : h.z(), at.scale(), turns);
                else hang(h, p, at, y, turns);
            }
        }
        rim();
    }

    private void add(Part part, SlotDef slot, double x, double y, double z, double scale, boolean turns) {
        ItemDisplay e = root.getWorld().spawn(root.getLocation(), ItemDisplay.class, d -> {
            tag(d);
            d.setItemStack(model(part.model()));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            dressed(d);
        });
        mount(new Piece(e, part, slot, x, y, z, (float) (scale * part.scale()), turns));
    }

    /** Un bloque del gancho, tal como estaba en el suelo. */
    private void hang(Boxes.Held h, Part part, SlotDef slot, double y, boolean turns) {
        BlockDisplay e = root.getWorld().spawn(root.getLocation(), BlockDisplay.class, d -> {
            tag(d);
            d.setBlock(h.data());
            dressed(d);
        });
        mount(new Piece(e, part, slot, h.x(), y, h.z(), 1, turns));
    }

    private void dressed(Display d) {
        d.setTeleportDuration(SMOOTH);
        d.setViewRange(v.def.height() > 6 || v.def.width() > 6 ? 3 : 1.5f);
        d.setRotation(v.yaw, pitch);
    }

    private void mount(Piece p) {
        p.entity().setTransformation(pose(p));
        root.addPassenger(p.entity());
        pieces.add(p);
        if (veiled != null && hidden(p, view)) veiled.hideEntity(plugin(), p.entity());
    }

    /** Si esa pieza no se le enseña a quien conduce con esa vista. */
    private boolean hidden(Piece p, ViewMode view) {
        if (p.part() == RIM || view == ViewMode.FULL) return false;
        if (at(p, SlotType.MOTION) || at(p, SlotType.REAR) && v.armSlot() != SlotType.REAR) return !view.running;
        if (at(p, SlotType.TOOL) || at(p, v.armSlot())) return !view.tool;
        return !(view == ViewMode.TOOL && at(p, SlotType.FRONT)); // la carrocería, y lo de delante que no es un brazo
    }

    private boolean at(Piece p, SlotType t) { return t != null && p.slot() != null && p.slot() == v.def.slots().get(t); }

    /** Cómo la ve ese jugador desde el asiento; al anterior se la devuelve entera. null = nadie la conduce. */
    void veil(Player p, ViewMode now) {
        if (now == ViewMode.FULL) p = null;
        if (p == veiled && (p == null || now == view)) return;
        for (Piece k : pieces) {
            boolean was = veiled != null && hidden(k, view), is = p != null && hidden(k, now);
            if (was && (!is || p != veiled) && veiled.isOnline()) veiled.showEntity(plugin(), k.entity());
            if (is && (!was || p != veiled)) p.hideEntity(plugin(), k.entity());
        }
        pieces.removeIf(k -> {
            if (k.part() == RIM) k.entity().remove();
            return k.part() == RIM;
        });
        veiled = p;
        view = now;
        rim();
    }

    private void rim() {
        if (veiled == null || !view.rim) return;
        add(RIM, null, v.def.seatX(), v.def.seat() + EYES, v.def.seatZ(), 1, v.def.turret());
        Display e = pieces.getLast().entity();
        e.setVisibleByDefault(false);
        veiled.showEntity(plugin(), e);
    }

    private static org.bukkit.plugin.Plugin plugin() { return org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(VehicleBody.class); }

    /** Dónde y cómo va una pieza ahora mismo, respecto a la raíz. */
    private Transformation pose(Piece p) {
        Vector3f at = new Vector3f((float) p.x(), (float) p.y(), (float) p.z()), size = new Vector3f(p.scale());
        Quaternionf q = new Quaternionf();
        SlotDef slot = p.slot();
        Part.Spin spin = p.part().spin();
        if (spin == Part.Spin.LOAD) { // crece desde el fondo de la caja
            float k = (float) Math.max(.02, full);
            at.y -= (1 - k) * (float) p.part().radius() * p.scale();
            size.y *= k;
        }
        if (spin.arm() && arm != null) {
            slot = v.def.slots().get(v.armSlot());
            Work w = v.module(v.armSlot()).work();
            boolean gantry = w.shape() == Work.Shape.GANTRY;
            if (!v.def.turret() && !gantry) q.rotateY(-rad(swing));
            Vector3f joint = switch (spin) {
                case TROLLEY -> new Vector3f(0, (float) arm.elbowH(), (float) arm.elbowR());
                case STICK -> new Vector3f(0, (float) arm.elbowH(), (float) arm.elbowR());
                case BUCKET -> new Vector3f(0, (float) arm.tipH(), (float) arm.tipR());
                default -> new Vector3f();
            };
            q.transform(joint);
            if (gantry) { // el puente va y viene, y el carro lo recorre
                double side = -Math.sin(rad(swing)) * arm.tipR(), along = Math.cos(rad(swing)) * arm.tipR();
                joint.set(spin == Part.Spin.BOOM ? 0 : (float) side, joint.y, (float) along);
            }
            q.rotateX((float) -switch (spin) {
                case TROLLEY -> 0;
                case BOOM -> arm.boom();
                case STICK -> arm.stick();
                default -> v.lifts() ? 0 : arm.stick() - .9 + curl; // las horquillas, siempre planas
            });
            if (spin == Part.Spin.STICK && (w.shape().hangs() || w.shape() == Work.Shape.CABLE || w.shape() == Work.Shape.TELESCOPIC)) { // se estira
                float stretch = (float) (arm.stickLength() / (w.stick() * slot.scale()));
                size.z *= stretch;
                at.z *= stretch;
            }
            q.transform(at).add(joint);
        } else if (spin == Part.Spin.CABLE) {
            reach(p, q, at, size);
        } else if (slot != null) {
            if (slot.yaw() != 0) q.rotateY(-rad(slot.yaw()));
            if (spin == Part.Spin.TIP || spin == Part.Spin.LOAD) q.rotateX((float) (tipped * .85));
            q.transform(at);
        }
        if (spin == Part.Spin.SCISSOR) { // se estira hacia arriba
            float tall = (float) p.part().radius() * 2 * p.scale();
            at.y += (float) v.raised / 2;
            size.y *= (tall + (float) v.raised) / tall;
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
        at.sub((float) v.def.seatX(), (float) (v.def.seat() + (spin == Part.Spin.RISE ? 0 : v.raised)), (float) v.def.seatZ());
        if (p.entity() instanceof BlockDisplay) return new Transformation(at.add(q.transform(new Vector3f(-.5f))), q, size, new Quaternionf()); // se pinta desde su esquina
        return new Transformation(at, q.mul(flip()), size, new Quaternionf());
    }

    /** El cable del cabrestante, de su ranura a lo que tira; recogido no se ve. */
    private void reach(Piece p, Quaternionf q, Vector3f at, Vector3f size) {
        Vehicle o = v.reeled;
        if (o == null) {
            size.set(0);
            return;
        }
        double yaw = Math.toRadians(v.yaw), dx = (o == v ? v.anchor.getX() + .5 : o.x) - v.x, dz = (o == v ? v.anchor.getZ() + .5 : o.z) - v.z, dy = (o == v ? v.anchor.getY() + .5 : o.y + .6) - v.y;
        Vector3f to = new Vector3f((float) (Math.cos(yaw) * dx + Math.sin(yaw) * dz), (float) dy, (float) (Math.cos(yaw) * dz - Math.sin(yaw) * dx));
        to.sub((float) p.slot().x(), (float) p.slot().y(), (float) p.slot().z()).sub(at);
        float far = to.length() - (o == v ? 0 : (float) o.def.length() / 2);
        if (far < .1) {
            size.set(0);
            return;
        }
        to.normalize();
        at.add(new Vector3f(to).mul(far / 2));
        q.set(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), to));
        size.z *= far / ((float) p.part().radius() * 2 * p.scale());
    }

    /** Recoloca todo tras subir o bajar la plataforma. */
    void raise() {
        if (!high()) below.setInteractionHeight((float) -(v.def.seat() + v.raised));
        pieces.forEach(p -> glide(p, SMOOTH));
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
            armR = restR(w, boom, stick);
            armH = restH(w, boom, v.def.slots().get(at));
            swing = v.def.turret() ? 0 : v.def.slots().get(at).yaw();
        }
        arm = switch (w.shape()) {
            case JOINTED -> ArmMath.reach(boom, stick, armR, armH);
            case CABLE -> ArmMath.cable(boom, armR, armH);
            case TELESCOPIC -> ArmMath.telescope(boom, armR, armH);
            case MAST -> ArmMath.mast(boom, stick, armR, armH);
            case CRANE -> ArmMath.crane(boom, armR, armH);
            case JIB -> ArmMath.trolley(ArmMath.NEAREST, boom, armR, armH);
            case GANTRY -> ArmMath.trolley(0, boom * 1.42, armR, armH);
        };
        armMoved = true;
    }

    /** Dónde queda la punta recogida: hacia delante y hacia arriba desde el pie. */
    private static double restR(Work w, double boom, double stick) {
        return switch (w.shape()) {
            case TELESCOPIC -> boom + .1;
            case MAST, GANTRY -> 0;
            case CRANE, JIB -> .5 * boom;
            default -> .6 * boom + .25 * stick;
        };
    }

    private static double restH(Work w, double boom, SlotDef slot) {
        return switch (w.shape()) {
            case JOINTED -> .15 * boom;
            case CABLE -> 0;
            case TELESCOPIC -> .5 - slot.y();
            case MAST -> .1;
            case CRANE -> .866 * boom - 1.5;
            case JIB, GANTRY -> -1.5;
        };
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
        double rest = v.def.turret() ? 0 : slot.yaw(), to = rest, r = restR(w, boom, stick), h = restH(w, boom, slot);
        if (w.shape() == Work.Shape.CRANE && v.loaded()) h -= 3; // que la carga no roce la pluma
        if (v.aim != null) {
            double dx = v.aim.getX() + .5 - v.x, dz = v.aim.getZ() + .5 - v.z;
            h = v.aim.getY() + (v.lifts() ? v.aimUp : .8) - v.y - slot.y();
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
                int most = w.shape().narrow() ? 40 : 85;
                to = rest + (w.shape() == Work.Shape.GANTRY ? side : Math.clamp(side, -most, most));
                if (v.forks()) { // las horquillas entran por debajo
                    r -= .75;
                    h -= .75;
                }
            }
        } else if (v.levers) {
            to = v.leverTurn;
            r = v.leverR;
            h = v.leverH - slot.y();
        } else if (v.speed == 0) {
            to = swing; // parado, la cabina se queda donde estaba
        }
        boolean hangs = w.shape().hangs(); // una grúa va despacio y se para justo encima
        double most = hangs ? .3 : 99, spin = w.shape() == Work.Shape.GANTRY && armR < .5 ? 180 : hangs ? 2.5 : 6;
        double turn = ArmMath.off(swing, to), nr = armR + Math.clamp((r - armR) * .2, -most, most), nh = armH + Math.clamp((h - armH) * .2, -most, most), ns = swing + Math.clamp(turn, -spin, spin);
        aimed = v.aim != null && Math.abs(turn) < (hangs ? 3 : 12) && Math.abs(r - nr) + Math.abs(h - nh) < (hangs ? .5 : 1.5);
        double nc = digging ? .5 * Math.sin(age * .35) : 0;
        if (Math.abs(ns - swing) + Math.abs(nr - armR) + Math.abs(nh - armH) + Math.abs(nc - curl) < .01) return;
        swing = ns;
        armR = nr;
        armH = nh;
        curl = nc;
        bend();
    }

    private ItemStack model(String key) {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> {
            m.setItemModel(NamespacedKey.fromString(key));
            if (v.color() < 0) return;
            var data = m.getCustomModelDataComponent(); // la chapa del modelo toma este color
            data.setColors(List.of(org.bukkit.Color.fromRGB(v.color())));
            m.setCustomModelDataComponent(data);
        });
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
        Location to = seat(root.getWorld());
        if (to.distanceSquared(root.getLocation()) > 1e-6) {
            root.teleport(to, TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            ground();
            carry();
        }
        trail();
        for (Piece p : pieces) {
            Display d = p.entity();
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
        double up = tipped + Math.clamp((v.status.equals("dumping") ? 1 : 0) - tipped, -.05, .05), load = age % 10 == 0 ? (double) v.cargoUsed() / v.cargo().size() : full;
        boolean tip = up != tipped, heap = Math.abs(load - full) > .001;
        tipped = up;
        full = load;
        for (Piece p : pieces) {
            Part.Spin spin = p.part().spin();
            switch (spin) {
                case TRACK -> { if (roll) show(p, age % 4 == 0 ? "" : "_on"); }
                case CHAIN -> { if (working && age % 2 == 0) show(p, age % 4 == 0 ? "" : "_on"); }
                case LIGHT -> { if (lampsChanged) show(p, on); }
                case BRAKE -> { if (brakesChanged) show(p, brake); }
                default -> { }
            }
            if (tip && spin == Part.Spin.TIP || (tip || heap) && spin == Part.Spin.LOAD) glide(p, 2);
            else if (spin == Part.Spin.CABLE) {
                if (age % 2 == 0 && (v.reeled != null || reeling)) glide(p, 2);
            }
            else if (bent && (p.turns() || spin.arm()) || roll && spin == Part.Spin.WHEEL) glide(p, 2);
            else if (slow && (working && spin == Part.Spin.DRILL || live && (spin == Part.Spin.FAN || spin == Part.Spin.RADAR))) glide(p, 4);
        }
        if (bent) armMoved = false;
        if (age % 2 == 0) reeling = v.reeled != null;
    }

    private void show(Piece p, String suffix) {
        ((ItemDisplay) p.entity()).setItemStack(model(p.part().model() + suffix));
    }

    private void glide(Piece p, int ticks) {
        p.entity().setInterpolationDelay(0);
        p.entity().setInterpolationDuration(ticks);
        p.entity().setTransformation(pose(p));
    }
}
