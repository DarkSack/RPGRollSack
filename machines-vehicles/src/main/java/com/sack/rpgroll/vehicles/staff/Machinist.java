package com.sack.rpgroll.vehicles.staff;

import com.sack.rpgroll.vehicles.vehicle.Attendant;
import com.sack.rpgroll.workers.api.WorkersAPI;
import com.sack.rpgroll.workers.core.behavior.MovementUtil;
import com.sack.rpgroll.workers.core.behavior.ProfessionBehavior;
import com.sack.rpgroll.workers.core.profession.Profession;
import com.sack.rpgroll.workers.core.worker.Worker;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** El maquinista de RPGRoll-Workers: atiende las plantas de quien lo contrató. Solo se carga con Workers puesto. */
public final class Machinist implements ProfessionBehavior {
    public static final String ID = "machinist";
    /** Ticks que se le dan a un viaje, y los que deja en paz una máquina a la que no pudo llegar o servir. */
    private static final int GIVE_UP = 1200, REST = 600;
    /** Paper congela a los aldeanos sin jugadores a esta distancia: ahí cada mitad del viaje tarda {@link #UNSEEN_LEG} ticks y no se camina. */
    // shortcut: es el valor de serie de entity-activation-range.villagers; léelo de spigot.yml si alguien lo cambia
    static final int SEEN = 32;
    private static final int UNSEEN_LEG = 160;

    private static final class Going {
        final Attendant.Trip trip;
        final int until;
        int leg; // cuándo empezó esta mitad
        boolean last;

        Going(Attendant.Trip trip, int now) {
            this.trip = trip;
            until = now + GIVE_UP;
            leg = now;
            last = trip.chore() == Attendant.Chore.START;
        }
    }

    private final Attendant plants;
    private final Map<UUID, Going> going = new HashMap<>();
    private final Map<UUID, Integer> resting = new HashMap<>();

    private Machinist(Attendant plants) { this.plants = plants; }

    /** Da de alta el oficio. */
    public static void register(Attendant plants) {
        WorkersAPI.get().registerBehavior(ID, new Machinist(plants));
    }

    /** El archivo de un oficio se acaba de copiar y Workers aún no lo ha leído. */
    public static void reread() { WorkersAPI.get().professions().reload(); }

    @Override public void work(Worker worker, LivingEntity body, Profession profession) {
        int now = Bukkit.getCurrentTick();
        UUID boss = worker.employerId();
        Going g = going.get(worker.id());
        if (g != null && (boss == null || now > g.until)) {
            if (now > g.until) resting.put(g.trip.machine(), now + REST);
            g = drop(worker, body);
        }
        if (boss == null) return;
        boolean unseen = body.getLocation().getNearbyPlayers(SEEN).isEmpty();
        if (unseen) home(worker, body); // congelado a medio camino no llegaría a comer ni a dormir
        if (g == null) {
            going.values().removeIf(o -> now > o.until); // los de quien murió o se fue a dormir
            resting.values().removeIf(until -> now > until);
            Location home = worker.homeLocation() != null && body.getWorld().equals(worker.homeLocation().getWorld()) ? worker.homeLocation() : body.getLocation();
            Attendant.Trip t = plants.next(boss, home, x -> !resting.containsKey(x.machine()) && going.values().stream().noneMatch(o -> o.trip.equals(x)));
            if (t == null) {
                hold(body, null);
                MovementUtil.stop(body);
                return;
            }
            going.put(worker.id(), g = new Going(t, now));
        }
        Location to = plants.stop(g.trip, g.last, boss);
        if (to != null && !g.last && (unseen ? now >= g.leg + UNSEEN_LEG : there(body, to, plants.arm(g.trip, false)))) {
            ItemStack s = plants.sample(g.trip, boss);
            hold(body, s);
            g.last = true;
            g.leg = now;
            to = s.isEmpty() ? null : plants.stop(g.trip, true, boss);
        }
        if (to == null) {
            drop(worker, body);
        } else if (g.last && (unseen ? now >= g.leg + UNSEEN_LEG : there(body, to, plants.arm(g.trip, true)))) {
            if (plants.finish(g.trip, boss)) body.swingMainHand(); else resting.put(g.trip.machine(), now + REST);
            drop(worker, body);
        } else if (!unseen) {
            MovementUtil.moveToward(body, to);
        }
    }

    private Going drop(Worker worker, LivingEntity body) {
        going.remove(worker.id());
        hold(body, null);
        return null;
    }

    /** Nadie lo ve: aparece en su hogar, si no está ya. */
    private static void home(Worker worker, LivingEntity body) {
        Location home = worker.homeLocation();
        if (home != null && body.getWorld().equals(home.getWorld()) && home.isChunkLoaded() && home.getNearbyPlayers(SEEN).isEmpty()
                && body.getLocation().distanceSquared(home) > 4) body.teleport(home);
    }

    private static boolean there(LivingEntity body, Location to, double arm) {
        Location at = body.getLocation();
        return at.getWorld().equals(to.getWorld()) && Math.hypot(at.getX() - to.getX(), at.getZ() - to.getZ()) <= arm && Math.abs(at.getY() - to.getY()) < 3;
    }

    /** En la mano, solo el aspecto: un papel con su modelo, que no vale nada si alguien se lo quita. */
    private static void hold(LivingEntity body, ItemStack s) {
        EntityEquipment hands = body.getEquipment();
        if (hands == null) return;
        ItemStack look = null;
        if (s != null && !s.isEmpty()) {
            look = new ItemStack(Material.PAPER);
            look.editMeta(m -> m.setItemModel(s.hasItemMeta() && s.getItemMeta().hasItemModel() ? s.getItemMeta().getItemModel() : s.getType().getKey()));
        }
        hands.setItemInMainHand(look);
        hands.setItemInMainHandDropChance(0);
    }
}
