package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.drive.ArmMath;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Barrel;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.Hopper;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/** Las cuatro formas de manejar un brazo. Decide cada tick dónde apunta y si trabaja; cavar lo hace el {@link Digger}. */
public final class Arms {
    /** Ticks entre dos paladas, los que un brazo y una grúa pueden tardar en llegar y los que se queda a la vista un aviso. */
    private static final int REST = 8, LATE = 80, SLOW = 260, NOTE = 40;
    private static final double TURN = 3, REACH = .12;

    private final VehicleService service;
    private final LangManager lang;
    /** Quién puede usar la máquina de otro. */
    private BiPredicate<Player, Vehicle> access = (p, v) -> v.owner.equals(p.getUniqueId());

    Arms(VehicleService service, LangManager lang) {
        this.service = service;
        this.lang = lang;
    }

    public void access(BiPredicate<Player, Vehicle> access) { this.access = access; }

    boolean allows(Player p, Vehicle v) { return access.test(p, v); }

    /** Pasa a otro modo y suelta lo que estuviera haciendo. */
    public void mode(Vehicle v, ArmMode mode, Player p) {
        reset(v);
        v.options = mode.in(v.options);
        service.changed(v);
        lang.send(p, "arm." + mode.key() + ".hint");
    }

    /** Espacio: apunta la pulsación. Se atiende en el siguiente tick. */
    public void press(Vehicle v) { v.pressed = true; }

    /** Clic: muerde con las palancas. Devuelve si lo usa el brazo. */
    public boolean click(Vehicle v) {
        if (v.levers) v.clicked = true;
        return v.levers;
    }

    void reset(Vehicle v) {
        v.levers = v.bite = v.unload = v.pressed = v.clicked = false;
        v.aim = null;
        v.load.clear();
    }

    /** Un tick de mandos. Devuelve si el brazo trabaja. */
    boolean tick(World w, Vehicle v, Player p, Input in, int now) {
        boolean pressed = v.pressed, clicked = v.clicked, jump = pressed || in != null && in.isJump();
        v.pressed = v.clicked = false;
        if (pressed) v.level = null; // la manguera vuelve a fijar hasta dónde llena
        // Las horquillas solo saben levantar y posar, y la manguera no tiene qué cargar
        ArmMode mode = v.lifts() ? ArmMode.HAUL : v.pours() && v.armMode() == ArmMode.HAUL ? ArmMode.BITE : v.armMode();
        if (v.auto || mode == ArmMode.HOLD) {
            if (!v.auto && !jump) v.aim = null;
            else service.digger().aim(w, v, p);
            return v.auto || jump;
        }
        if (mode == ArmMode.LEVERS && pressed) {
            end(v, now, null);
            v.levers = !v.levers;
            if (v.levers) v.body.grab();
            w.playSound(v.body.root().getLocation(), Sound.BLOCK_LEVER_CLICK, .7f, v.levers ? 1.2f : .8f);
        }
        if (!v.bite && now >= v.armRest) {
            switch (mode) {
                case BITE -> { if (jump) look(w, v, p, now); }
                case HAUL -> {
                    if (pressed && (v.lifts() ? !v.loaded() : v.load.isEmpty())) look(w, v, p, now);
                    else if (pressed) over(w, v, p, now);
                }
                case LEVERS -> {
                    if (!v.levers) break;
                    Block b = move(w, v, p, in);
                    if (clicked && b != null) begin(v, b, BlockFace.UP, now);
                    else if (clicked) note(v, now, "aim");
                }
                default -> { }
            }
        }
        if (v.bite && (!service.digger().reaches(v, v.aim) || !v.body.aimed() && now - v.biteAt > (v.module(v.armSlot()).work().shape().hangs() ? SLOW : LATE))) end(v, now, "aim");
        return v.bite;
    }

    /** Una palada donde mira el piloto. */
    private void look(World w, Vehicle v, Player p, int now) {
        v.unloadTo = null;
        v.aimUp = .8;
        if (v.lifts() && v.head().hoist()) {
            Location eye = p.getEyeLocation();
            var hit = w.rayTrace(eye, eye.getDirection(), v.armReach() + 6, FluidCollisionMode.NEVER, true, .1, e -> service.of(e) != null && service.of(e) != v);
            Vehicle o = hit == null || hit.getHitEntity() == null ? null : service.of(hit.getHitEntity());
            if (o != null) {
                Block b = w.getBlockAt((int) Math.floor(o.x), Math.min(w.getMaxHeight() - 1, (int) Math.floor(o.y + o.def.height())), (int) Math.floor(o.z));
                String no = service.digger().reaches(v, b) ? service.boxes().refuses(v, p, o) : "aim";
                if (no != null) {
                    note(v, now, no);
                    return;
                }
                begin(v, b, BlockFace.UP, now);
                v.aimUp = o.y + o.def.height() - b.getY();
                v.unloadTo = o;
                return;
            }
        }
        service.digger().aim(w, v, p);
        if (v.aim != null && v.lifts() && v.head().load() > 0) { // el gancho baja hasta lo alto de lo que coge
            int up = 0;
            while (up < v.head().load() - 1 && v.aim.getRelative(0, up + 1, 0).getType() == v.aim.getType()) up++;
            v.aimUp = up + 1;
        }
        if (v.aim == null) note(v, now, "aim");
        else begin(v, v.aim, v.aimFace, now);
    }

    private static void begin(Vehicle v, Block b, BlockFace face, int now) {
        v.aim = b;
        v.aimFace = face;
        v.bite = true;
        v.refused.clear();
        v.biteAt = now;
    }

    /** Mueve la punta con las teclas y la mirada. Devuelve el bloque que tiene debajo, o null. */
    private Block move(World w, Vehicle v, Player p, Input in) {
        double most = v.armReach();
        int turn = (in.isRight() ? 1 : 0) - (in.isLeft() ? 1 : 0), out = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0);
        v.leverTurn += turn * TURN;
        if (!v.def.turret()) {
            double rest = v.def.slots().get(v.armSlot()).yaw();
            int side = v.module(v.armSlot()).work().shape().narrow() ? 40 : 85;
            v.leverTurn = rest + Math.clamp(ArmMath.off(rest, v.leverTurn), -side, side);
        }
        v.leverR = Math.clamp(v.leverR + out * REACH, most * .3, most);
        v.leverH = ArmMath.height(p.getPitch(), most);
        Location tip = v.body.tip();
        if (tip.getBlockY() < w.getMinHeight() || tip.getBlockY() >= w.getMaxHeight() || !w.isChunkLoaded(tip.getBlockX() >> 4, tip.getBlockZ() >> 4)) return null;
        Block b = tip.getBlock();
        for (int i = 0; i < 4 && solid(b); i++) b = b.getRelative(BlockFace.UP); // la punta se apoya en el suelo, no se hunde
        v.leverH = Math.max(v.leverH, b.getY() + .1 - v.y);
        for (int i = 0; i < 2 && !solid(b); i++) b = b.getRelative(BlockFace.DOWN);
        return solid(b) && service.digger().reaches(v, b) ? b : null;
    }

    private static boolean solid(Block b) { return !b.isEmpty() && !b.isLiquid() && !b.isPassable(); }

    /** Lleva la carga a donde mira el piloto: otra máquina, un cofre o el suelo. */
    private void over(World w, Vehicle v, Player p, int now) {
        Location eye = p.getEyeLocation();
        var hit = w.rayTrace(eye, eye.getDirection(), v.armReach() + 6, FluidCollisionMode.NEVER, true, .1, e -> !v.lifts() && service.of(e) != null && service.of(e) != v);
        Vehicle to = hit == null || hit.getHitEntity() == null ? null : service.of(hit.getHitEntity());
        Block b = to != null ? w.getBlockAt((int) Math.floor(to.x), (int) Math.floor(to.y + to.def.height()), (int) Math.floor(to.z)) : hit == null ? null : hit.getHitBlock();
        if (b == null || !service.digger().reaches(v, b)) {
            note(v, now, "aim");
            return;
        }
        begin(v, b, hit.getHitBlockFace() == null ? BlockFace.UP : hit.getHitBlockFace(), now);
        v.aimUp = v.lifts() && !v.forks() ? Boxes.target(v).getY() - b.getY() + (v.hung != null ? v.hung.def.height() : Boxes.tall(v)) : .8;
        v.unload = true;
        v.unloadTo = to;
    }

    /** El cucharón ya está encima: suelta la carga. Sale de la bodega, que es donde estaba guardada. */
    void unload(World w, Vehicle v, Player p, int now) {
        Vehicle to = v.unloadTo;
        Container box = to == null ? box(v.aim) : null;
        if (to != null && (to.world == null || !access.test(p, to)) || box != null && !opens(p, box)) {
            end(v, now, "locked");
            return;
        }
        List<ItemStack> left = new ArrayList<>(), dropped = new ArrayList<>();
        for (ItemStack s : v.load) {
            int has = 0;
            for (int i = 0; i < v.cargo().size(); i++) if (s.isSimilar(v.cargo().get(i))) has += v.cargo().get(i).getAmount();
            ItemStack all = s.asQuantity(Math.min(has, s.getAmount())); // pudo sacarlo de la bodega mientras tanto
            if (all.isEmpty()) continue;
            int in = all.getAmount();
            if (to != null) in = to.cargo().insert(all, false);
            else if (box != null) in = store(box, all);
            else dropped.add(all);
            take(v, all, in);
            if (in < all.getAmount()) left.add(all.asQuantity(all.getAmount() - in));
        }
        v.load.clear();
        v.load.addAll(left);
        if (to != null) service.changed(to);
        service.placed(v); // pronto a la base: antes perderla en un corte que tenerla dos veces
        Location at = v.aim.getRelative(v.aimFace).getLocation().add(.5, .3, .5);
        dropped.forEach(s -> split(s).forEach(one -> w.dropItem(at, one)));
        w.playSound(at, Sound.BLOCK_GRAVEL_PLACE, 1, .7f);
        end(v, now, left.isEmpty() ? "dumped" : "no_room");
    }

    /** Los que solo guardan: en un horno o en una máquina, cada casilla es para una cosa. */
    Container box(Block b) {
        return !service.isDevice(b) && b.getState(false) instanceof Container c && (c instanceof Chest || c instanceof Barrel || c instanceof ShulkerBox || c instanceof Hopper) ? c : null;
    }

    /** Mete en ese cofre lo que quepa y devuelve cuánto. Como en el juego, una shulker no entra en otra. */
    static int store(Container box, ItemStack s) {
        if (box instanceof ShulkerBox && s.getType().name().endsWith("SHULKER_BOX")) return 0;
        return s.getAmount() - box.getInventory().addItem(s.clone()).values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    private static void take(Vehicle v, ItemStack s, int amount) {
        for (int i = 0; i < v.cargo().size() && amount > 0; i++) {
            ItemStack at = v.cargo().get(i);
            if (!s.isSimilar(at)) continue;
            int n = Math.min(amount, at.getAmount());
            v.cargo().extract(i, n, false);
            amount -= n;
        }
    }

    private static List<ItemStack> split(ItemStack s) {
        List<ItemStack> out = new ArrayList<>();
        for (int n = s.getAmount(); n > 0; n -= s.getMaxStackSize()) out.add(s.asQuantity(Math.min(n, s.getMaxStackSize())));
        return out;
    }

    /** Si ese jugador podría abrirlo con la mano: lo dicen el candado del juego y los plugins de protección. */
    static boolean opens(Player p, Container box) {
        if (box.isLocked()) return false;
        PlayerInteractEvent e = new PlayerInteractEvent(p, Action.RIGHT_CLICK_BLOCK, null, box.getBlock(), BlockFace.UP, EquipmentSlot.HAND);
        return e.callEvent() && e.useInteractedBlock() != Event.Result.DENY;
    }

    /** Después de cavar un tick: si la palada acabó, recoge el brazo. */
    void after(Vehicle v, int now) {
        if (!v.bite || v.status.equals("digging") || v.status.equals("pouring")) return;
        end(v, now, v.status.equals("on") ? null : v.status);
    }

    /** Apunta en la carga lo que acaba de entrar en la bodega. */
    static void loaded(Vehicle v, ItemStack s, int amount) {
        if (!v.bite || v.armMode() != ArmMode.HAUL) return;
        for (int i = 0; i < v.load.size(); i++) {
            if (!v.load.get(i).isSimilar(s)) continue;
            v.load.set(i, v.load.get(i).asQuantity(v.load.get(i).getAmount() + amount));
            return;
        }
        v.load.add(s.asQuantity(amount));
    }

    /** Lo que se lee con el brazo recogido. */
    static String idle(Vehicle v) {
        return v.levers ? "levers" : !v.load.isEmpty() ? "loaded" : v.loaded() ? "carrying" : v.tow != null ? "towing" : "idle";
    }

    static void end(Vehicle v, int now, String why) {
        v.bite = v.unload = false;
        v.unloadTo = null;
        v.aim = null;
        v.armRest = now + REST;
        if (why != null) note(v, now, why);
    }

    static void note(Vehicle v, int now, String why) {
        v.status = why;
        v.noteUntil = now + NOTE;
    }
}
