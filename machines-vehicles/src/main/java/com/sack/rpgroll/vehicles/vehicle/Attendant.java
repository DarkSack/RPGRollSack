package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Lo que hace por una planta alguien que no es un jugador: llevarle material del cofre de entrada, vaciarla en el de salida y
 * encenderla. Trabaja con los permisos de quien lo contrató. Nada viaja con él: al llegar, lo del cofre pasa a la máquina, o al
 * revés, de una vez y por el mismo camino que las cintas, así que un corte ni lo pierde ni lo duplica.
 */
public final class Attendant {
    /** Con menos que esto dentro va a por más, y con esto hecho ya merece el viaje. */
    private static final int HALF = 32;

    public enum Chore { START, LOAD, UNLOAD }

    /** Un viaje: con {@link Chore#LOAD}, del cofre a la máquina; con {@link Chore#UNLOAD}, al revés; {@link Chore#START} no toca cofres. */
    public record Trip(UUID machine, Chore chore) {}

    private final VehicleService service;
    private final UtilitiesApi api;
    private final double reach;
    private final int load;

    Attendant(VehicleService service, UtilitiesApi api, double reach, int load) {
        this.service = service;
        this.api = api;
        this.reach = reach;
        this.load = load;
    }

    public double reach() { return reach; }

    /** Lo primero que haga falta en las plantas de {@code boss} a menos de {@link #reach} de {@code home}, de la más cercana a la más lejana; null si nada. */
    public Trip next(UUID boss, Location home, Predicate<Trip> free) {
        return service.all().stream().filter(v -> home.getWorld().getName().equals(v.world) && far(v, home) <= reach * reach && serves(v, boss))
                .sorted(Comparator.comparingDouble(v -> far(v, home))).map(v -> new Trip(v.id, chore(v, boss)))
                .filter(t -> t.chore() != null && free.test(t)).findFirst().orElse(null);
    }

    private static double far(Vehicle v, Location l) {
        return (v.x - l.getX()) * (v.x - l.getX()) + (v.y - l.getY()) * (v.y - l.getY()) + (v.z - l.getZ()) * (v.z - l.getZ());
    }

    /** Aparcada, con algún cofre elegido y de alguien que confía en él. */
    private boolean serves(Vehicle v, UUID boss) {
        return v.body != null && v.alone() && v.speed == 0 && v.hungBy == null && (v.takeFrom != null || v.leaveIn != null)
                && (v.owner.equals(boss) || api.trusts(v.owner, boss));
    }

    private Chore chore(Vehicle v, UUID boss) {
        Block from = chest(v, v.takeFrom, boss), to = v.plant() ? chest(v, v.leaveIn, boss) : null;
        int waiting = 0, made = 0;
        for (int i = 0; i < v.cargo().size(); i++) {
            if (i < v.inputs()) waiting += v.cargo().get(i).getAmount(); else made += v.cargo().get(i).getAmount();
        }
        Processor belts = service.processor();
        boolean busy = v.drill && (v.status.equals("processing") || v.status.equals("sorting")); // v.job es null un instante entre una receta y otra
        return pick(v.drill || v.body.pilot() != null, v.energy > 0, busy, waiting, made,
                from != null && belts.feed(v, from, 1, true) > 0, to != null && belts.empty(v, to, 1, true) > 0);
    }

    /** Vaciarla va antes: llena no trabaja. Parada se le lleva aunque tenga algo, que puede faltarle el otro ingrediente. */
    static Chore pick(boolean on, boolean power, boolean busy, int waiting, int made, boolean canLoad, boolean canUnload) {
        if (canUnload && (made >= HALF || !busy)) return Chore.UNLOAD;
        if (!on && power && waiting > 0) return Chore.START;
        return canLoad && (waiting < HALF || !busy) ? Chore.LOAD : null;
    }

    /** El cofre elegido, si sigue ahí, a mano y quien lo contrató puede abrirlo; null si no. */
    private Block chest(Vehicle v, BlockPos p, UUID boss) {
        World w = p == null ? null : Bukkit.getWorld(p.world());
        if (w == null || !p.world().equals(v.world) || !w.isChunkLoaded(p.x() >> 4, p.z() >> 4) || !near(v, p)) return null;
        Block b = w.getBlockAt(p.x(), p.y(), p.z());
        Container box = service.arms().box(b);
        if (box == null || box.isLocked() || !service.processor().ready(b)) return null;
        // Se le permitió a quien lo eligió; si está conectado se vuelve a preguntar, por si la protección cambió
        Player p1 = Bukkit.getPlayer(boss);
        return p1 == null ? v.refused.contains(b) ? null : b : Processor.may(v, p1, box) ? b : null;
    }

    private boolean near(Vehicle v, BlockPos p) {
        return Math.max(Math.abs(p.x() + .5 - v.x), Math.max(Math.abs(p.y() - v.y), Math.abs(p.z() + .5 - v.z))) <= reach;
    }

    /** Adónde ir primero ({@code last} falso) y después; null si el viaje ya no tiene sentido. */
    public Location stop(Trip t, boolean last, UUID boss) {
        Vehicle v = service.byId(t.machine());
        if (v == null || v.world == null || !serves(v, boss)) return null;
        if (t.chore() == Chore.START || (t.chore() == Chore.LOAD) == last) return new Location(v.body.root().getWorld(), v.x, v.y, v.z);
        Block b = chest(v, t.chore() == Chore.LOAD ? v.takeFrom : v.leaveIn, boss);
        return b == null ? null : b.getLocation().add(.5, 0, .5);
    }

    /** A cuánto del centro de esa parada ya llega con las manos. */
    public double arm(Trip t, boolean last) {
        Vehicle v = service.byId(t.machine());
        return t.chore() == Chore.START || (t.chore() == Chore.LOAD) == last ? Math.max(v.def.length(), v.def.width()) / 2 + 1.8 : 2.5;
    }

    /** Lo primero que moverá, para enseñarlo en su mano; vacío si nada. */
    public ItemStack sample(Trip t, UUID boss) {
        Vehicle v = service.byId(t.machine());
        Block from = v == null || t.chore() != Chore.LOAD ? null : chest(v, v.takeFrom, boss);
        if (from != null) for (ItemStack s : api.chests().contents(BlockPos.of(from))) if (s != null && !s.isEmpty() && v.cargo().insert(s.asOne(), true) > 0) return s;
        if (v != null && t.chore() == Chore.UNLOAD) for (int i = v.inputs(); i < v.cargo().size(); i++) if (!v.cargo().get(i).isEmpty()) return v.cargo().get(i);
        return ItemStack.empty();
    }

    /** Llegó: hace el cambio. Falso si ya no había nada que hacer. */
    public boolean finish(Trip t, UUID boss) {
        Vehicle v = service.byId(t.machine());
        if (v == null || v.world == null || !serves(v, boss)) return false;
        if (t.chore() == Chore.START) {
            if (v.drill || v.body.pilot() != null) return false;
            service.start(v, boss);
            return true;
        }
        Block b = chest(v, t.chore() == Chore.LOAD ? v.takeFrom : v.leaveIn, boss);
        if (b == null) return false;
        return (t.chore() == Chore.LOAD ? service.processor().feed(v, b, load, false) : service.processor().empty(v, b, load, false)) > 0;
    }

    /** Elige el cofre de entrada o el de salida de una planta. Null si vale; si no, la clave de por qué no. */
    public String choose(Player p, Vehicle v, Block b, boolean entry) {
        Container box = service.arms().box(b);
        BlockPos pos = BlockPos.of(b), other = entry ? v.leaveIn : v.takeFrom;
        if (box == null) return "staff.no_chest";
        if (!pos.world().equals(v.world) || !near(v, pos)) return "staff.far";
        if (!Arms.opens(p, box)) return "staff.not_yours";
        if (other != null && api.chests().halves(pos).contains(other)) return "staff.same";
        if (entry) v.takeFrom = pos; else v.leaveIn = pos;
        v.refused.remove(b);
        service.changed(v);
        return null;
    }

    public void forget(Vehicle v) {
        v.takeFrom = v.leaveIn = null;
        service.changed(v);
    }
}
