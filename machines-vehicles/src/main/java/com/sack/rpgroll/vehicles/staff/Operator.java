package com.sack.rpgroll.vehicles.staff;

import com.sack.rpgroll.vehicles.vehicle.Autopilot;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.workers.api.WorkersAPI;
import com.sack.rpgroll.workers.core.behavior.MovementUtil;
import com.sack.rpgroll.workers.core.behavior.ProfessionBehavior;
import com.sack.rpgroll.workers.core.profession.Profession;
import com.sack.rpgroll.workers.core.worker.Worker;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Los oficios de RPGRoll-Workers que conducen: se suben a una máquina de las suyas con zona encargada y la llevan. Solo se carga con Workers puesto. */
public final class Operator implements ProfessionBehavior {
    /** El perforista, con las perforadoras, y el talador, con las taladoras. */
    public static final String DRILLER = "driller", FELLER = "feller";
    /** Ticks que sigue a los mandos desde la última vez que le tocó trabajar, y lo que se le da para llegar andando: después, sube igual. */
    private static final int HOLD = 300, WALK = 600;

    /** Hacia qué máquina va y desde cuándo. */
    private record Walk(UUID machine, int since) {}

    private final Autopilot machines;
    private final double reach;
    private final boolean fells;
    private final Map<UUID, Walk> walks = new HashMap<>();

    private Operator(Autopilot machines, double reach, boolean fells) {
        this.machines = machines;
        this.reach = reach;
        this.fells = fells;
    }

    /** Da de alta los dos oficios. */
    public static void register(Autopilot machines, double reach) {
        WorkersAPI.get().registerBehavior(DRILLER, new Operator(machines, reach, false));
        WorkersAPI.get().registerBehavior(FELLER, new Operator(machines, reach, true));
    }

    @Override public void work(Worker worker, LivingEntity body, Profession profession) {
        UUID boss = worker.employerId();
        if (boss == null) return; // despedido a los mandos: deja de seguir, vuelve y se baja
        Vehicle v = machines.driven(worker.id());
        if (v != null) {
            machines.keep(v, HOLD);
            return;
        }
        Location home = worker.homeLocation() != null && body.getWorld().equals(worker.homeLocation().getWorld()) ? worker.homeLocation() : body.getLocation();
        v = machines.open(boss, home, reach, fells);
        if (v == null) {
            walks.remove(worker.id());
            MovementUtil.stop(body);
            return;
        }
        int now = Bukkit.getCurrentTick();
        UUID machine = v.id;
        Walk walk = walks.get(worker.id());
        if (walk == null || !walk.machine().equals(machine)) walks.put(worker.id(), walk = new Walk(machine, now));
        Location to = new Location(body.getWorld(), v.x, v.y, v.z);
        // Sin jugadores cerca, Paper lo tiene congelado: no se le hace andar
        boolean there = body.getLocation().distance(to) <= v.def.length() / 2 + 2 || body.getLocation().getNearbyPlayers(Machinist.SEEN).isEmpty();
        if (there || now - walk.since() > WALK) {
            walks.remove(worker.id());
            MovementUtil.stop(body);
            machines.board(v, body, boss, worker.homeLocation(), HOLD);
        } else {
            MovementUtil.moveToward(body, to);
        }
    }
}
