package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.Work;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Las plantas: procesan con las recetas de las máquinas de Utilities, clasifican, y meten y sacan por sus cintas. Trabajan cada
 * {@link #EVERY} ticks, también sin nadie dentro. Los ingredientes se gastan al acabar, junto con la salida.
 */
final class Processor {
    static final int EVERY = 10;
    /** Cada cuánto busca cofres la clasificadora, cuántos atiende y cuántas pilas distintas mira cada vez. */
    private static final int LOOK_AGAIN = 100, HOMES = 48, KINDS = 3;
    private static final double NEAR = .8, FAR = 1.4;
    private static final int BUCKET = 1000;

    record Job(UtilRecipe recipe, int operations, int duration, long perTick, int progress) {}

    private final VehicleService service;
    private final UtilitiesApi api;

    Processor(VehicleService service, UtilitiesApi api) {
        this.service = service;
        this.api = api;
    }

    // --- Lo que admite ---

    private static List<String> stations(Vehicle v) {
        return v.plant() ? v.module(SlotType.FRONT).work().recipes() : List.of();
    }

    /** Si alguna de sus recetas gasta ese líquido. */
    boolean drinks(Vehicle v, String fluid) {
        return stations(v).stream().anyMatch(s -> api.machineRecipes().fluids(s).contains(fluid));
    }

    /** Ingredientes, cubos llenos de lo que beba y lo que queme su motor. */
    boolean feeds(Vehicle v, ItemStack item) {
        for (ModuleDef m : v.fitted()) if (m.stat("burn", 0) > 0 && m.items().has(item.getType()) && !item.hasItemMeta()) return true;
        String key = api.recipeItems().keyOf(item);
        if (key == null) return false;
        MachineRecipes all = api.machineRecipes();
        for (String s : stations(v)) {
            // Reciclar una pieza con nombre o encantamientos los perdería
            if (all.ingredients(s).contains(key) && (!all.recycled(s, key) || api.recipeItems().clean(item, key))) return true;
        }
        return api.fluidIn(item).filter(f -> drinks(v, f)).isPresent();
    }

    // --- Procesar ---

    void process(World w, Vehicle v, Player p, SlotType at, int now) {
        if (now % EVERY != 0) return;
        ModuleDef tool = v.module(at);
        for (int n = per(tool.stat("suction", 0)); n > 0 && service.hauler().suck(w, v, p, at, true) > 0; n--) service.changed(v);
        bucket(v);
        String stop = null;
        boolean worked = false;
        for (int left = EVERY; left > 0; ) {
            if (v.job == null || affordable(v, v.job.recipe(), 1, have(v)) == 0) { // nada en marcha, o se llevaron lo que se procesaba
                v.job = null;
                stop = start(v, tool);
                if (stop != null) break;
            }
            Job job = v.job;
            int n = Math.min(left, job.duration() - job.progress());
            if (job.perTick() > 0) n = (int) Math.min(n, v.energy / job.perTick());
            v.energy -= n * job.perTick();
            left -= n;
            worked |= n > 0;
            v.job = job = new Job(job.recipe(), job.operations(), job.duration(), job.perTick(), job.progress() + n);
            if (job.progress() < job.duration()) {
                stop = "no_energy"; // solo cuenta si no avanzó nada
                break;
            }
            if (!finish(v, job)) {
                stop = "full";
                break;
            }
            v.job = null;
            w.playSound(v.body.root().getLocation(), Sound.BLOCK_GRINDSTONE_USE, .5f, .6f);
            w.spawnParticle(Particle.CLOUD, v.x, v.y + v.def.height(), v.z, 3, .4, .1, .4, .01);
        }
        v.status = worked ? "processing" : stop == null ? "on" : stop;
        belts(w, v, p);
        if (worked) service.changed(v);
    }

    /** La parte hecha de lo que está en marcha, de 0 a 1; 0 si nada. */
    static double progress(Vehicle v) {
        return v.job == null ? 0 : (double) v.job.progress() / v.job.duration();
    }

    /** Null si ya hay algo en marcha; si no, por qué no empieza nada. */
    private String start(Vehicle v, ModuleDef tool) {
        MachineRecipes all = api.machineRecipes();
        Map<String, Integer> have = have(v);
        boolean any = false, dry = false, full = false;
        for (String station : tool.work().recipes()) {
            List<UtilRecipe> tries = new ArrayList<>();
            for (String key : have.keySet()) { // en el orden de las ranuras, y con cada cosa antes lo que lleva más ingredientes
                for (UtilRecipe r : all.of(station)) if (r.inputs().stream().anyMatch(i -> i.key().equals(key))) tries.add(r);
            }
            tries.addAll(all.free(station));
            any |= !all.of(station).isEmpty() || !all.free(station).isEmpty();
            for (UtilRecipe r : tries) {
                if (r.inputs().stream().anyMatch(i -> have.getOrDefault(i.key(), 0) < i.amount())) continue;
                int n = affordable(v, r, tool.work().batch(), have);
                dry |= n == 0;
                if (n == 0) continue;
                n = fitting(v, r, n);
                full |= n == 0;
                if (n == 0) continue;
                int ticks = Math.max(1, (int) Math.round(r.ticks() / Math.max(.05, v.stats().mul("dig-rate"))));
                v.job = new Job(r, n, ticks, (long) Math.ceil(r.energy() * n * v.stats().mul("dig-energy") / ticks), 0);
                return null;
            }
        }
        return !any ? "no_recipes" : full ? "full" : dry ? "no_fluid" : "no_input";
    }

    private Map<String, Integer> have(Vehicle v) {
        Map<String, Integer> out = new LinkedHashMap<>();
        RecipeItems items = api.recipeItems();
        for (int i = 0; i < v.inputs(); i++) {
            ItemStack s = v.cargo().get(i);
            String key = s.isEmpty() ? null : items.keyOf(s);
            if (key != null) out.merge(key, s.getAmount(), Integer::sum);
        }
        return out;
    }

    /** Cuántas veces alcanza lo que hay, como mucho {@code max}. shortcut: un solo depósito de entrada; las recetas de dos líquidos nunca alcanzan. */
    private static int affordable(Vehicle v, UtilRecipe r, int max, Map<String, Integer> have) {
        int out = max;
        for (Part p : r.inputs()) out = Math.min(out, have.getOrDefault(p.key(), 0) / p.amount());
        for (Map.Entry<String, Long> c : r.catalyst().entrySet()) if (!c.getKey().equals(v.fluid) || v.mB < c.getValue()) return 0;
        for (Map.Entry<String, Long> f : r.fluidInputs().entrySet()) {
            if (!f.getKey().equals(v.fluid)) return 0;
            out = (int) Math.min(out, (v.mB - r.catalyst().getOrDefault(f.getKey(), 0L)) / f.getValue());
        }
        return out;
    }

    /** Cuántas caben en la salida con todas las extras, como mucho {@code max}: así al acabar nunca se pierde nada. */
    private int fitting(Vehicle v, UtilRecipe r, int max) {
        int n = max;
        while (n > 0 && !fits(v, r, n)) n /= 2;
        return n;
    }

    private boolean fits(Vehicle v, UtilRecipe r, int n) {
        List<ItemStack> out = outputs(r, n, r.extras().stream().map(e -> e.amount() * n).toList());
        if (out == null || !v.cargo().insertAll(out, v.inputs(), v.cargo().size(), true)) return false;
        if (r.fluidOutputs().isEmpty()) return true;
        Map.Entry<String, Long> f = r.fluidOutputs().entrySet().iterator().next();
        return r.fluidOutputs().size() == 1 && (v.made == null || v.made.equals(f.getKey())) && v.madeMb + f.getValue() * n <= v.tank();
    }

    /** Las pilas que salen; null si alguna no se puede crear. */
    private List<ItemStack> outputs(UtilRecipe r, int n, List<Integer> extras) {
        List<Part> parts = new ArrayList<>();
        if (!r.output().equals(Part.EMPTY)) parts.add(new Part(r.output().key(), r.output().amount() * n));
        for (int i = 0; i < extras.size(); i++) if (extras.get(i) > 0) parts.add(new Part(r.extras().get(i).key(), extras.get(i)));
        List<ItemStack> out = new ArrayList<>();
        for (Part p : parts) {
            List<ItemStack> made = api.recipeItems().outputs(p);
            if (made.isEmpty()) return null;
            out.addAll(made);
        }
        return out;
    }

    /** Cambia las entradas por la salida; falso, sin tocar nada, si no cabe. */
    private boolean finish(Vehicle v, Job job) {
        UtilRecipe r = job.recipe();
        int n = affordable(v, r, job.operations(), have(v));
        // Se mira el máximo antes de tirar la suerte: si solo cupiera una mala tirada, esperar daría la buena gratis
        if (n == 0 || !fits(v, r, n)) return false;
        List<Integer> luck = r.extras().stream().map(e -> {
            int got = 0;
            for (int i = 0; i < n; i++) if (ThreadLocalRandom.current().nextDouble() < e.chance()) got += e.amount();
            return got;
        }).toList();
        v.cargo().insertAll(outputs(r, n, luck), v.inputs(), v.cargo().size(), false);
        for (Part p : r.inputs()) {
            int left = p.amount() * n;
            for (int i = 0; i < v.inputs() && left > 0; i++) {
                if (p.key().equals(api.recipeItems().keyOf(v.cargo().get(i)))) left -= v.cargo().extract(i, left, false).getAmount();
            }
        }
        r.fluidInputs().values().forEach(mB -> v.mB -= mB * n);
        if (v.mB == 0) v.fluid = null;
        r.fluidOutputs().forEach((f, mB) -> {
            v.made = f;
            v.madeMb += mB * n;
        });
        return true;
    }

    /** Vacía en el depósito un cubo de la entrada; el vacío queda en la salida. */
    private void bucket(Vehicle v) {
        if (v.tank() - v.mB < BUCKET) return;
        for (int i = 0; i < v.inputs(); i++) {
            ItemStack s = v.cargo().get(i);
            String fluid = s.isEmpty() ? null : api.fluidIn(s).orElse(null);
            if (fluid == null || v.fluid != null && !v.fluid.equals(fluid) || !drinks(v, fluid)
                    || !v.cargo().insertAll(List.of(new ItemStack(Material.BUCKET)), v.inputs(), v.cargo().size(), false)) continue;
            v.cargo().extract(i, 1, false);
            v.fluid = fluid;
            v.mB += BUCKET;
            service.changed(v);
            return;
        }
    }

    // --- Cintas ---

    private static int per(double perSecond) { return perSecond <= 0 ? 0 : Math.max(1, (int) Math.round(perSecond * EVERY / 20)); }

    /** Aparcada, saca lo hecho por detrás y mete lo que le sirva del cofre de delante. */
    private void belts(World w, Vehicle v, Player p) {
        if (v.speed != 0 || v.hungBy != null) return;
        int out = per(v.stats().sum("outlet")), in = per(v.stats().sum("feed"));
        for (int i = v.inputs(); i < v.cargo().size() && out > 0; i++) { // la clasificadora no tiene mitad de salida
            ItemStack s = v.cargo().get(i);
            int n = s.isEmpty() ? 0 : give(w, v, p, s.asQuantity(Math.min(out, s.getAmount())));
            if (n == 0) continue;
            v.cargo().extract(i, n, false);
            service.placed(v);
            out -= n;
        }
        Block from = in == 0 ? null : end(w, v, p, SlotType.FRONT);
        if (from != null) feed(v, from, in, false);
    }

    /** Pasa de ese cofre a la bodega hasta {@code in} de lo que le sirva; cuánto. */
    int feed(Vehicle v, Block from, int in, boolean simulate) {
        ChestStore chests = api.chests();
        List<ItemStack> has = chests.contents(BlockPos.of(from));
        int moved = 0;
        for (int i = 0; i < has.size() && moved < in; i++) {
            ItemStack s = has.get(i);
            if (s == null || s.isEmpty()) continue;
            int room = 2 * s.getMaxStackSize() - v.cargo().count(s, v.inputs()); // que una cosa no ocupe el sitio de las demás
            int n = room <= 0 ? 0 : v.cargo().insert(s.asQuantity(Math.min(Math.min(in - moved, room), s.getAmount())), simulate);
            if (n == 0) continue;
            moved += n;
            if (simulate) continue;
            chests.take(BlockPos.of(from), i, n);
            service.placed(v);
        }
        return moved;
    }

    /** Pasa a ese cofre hasta {@code out} de lo hecho, o de lo picado si no es una planta; cuánto. */
    int empty(Vehicle v, Block to, int out, boolean simulate) {
        int moved = 0;
        for (int i = v.plant() ? v.inputs() : 0; i < v.cargo().size() && moved < out; i++) {
            ItemStack s = v.cargo().get(i);
            if (!v.plant() && Autopilot.keeps(v, s)) continue;
            int n = s.isEmpty() ? 0 : api.chests().insert(BlockPos.of(to), s.asQuantity(Math.min(out - moved, s.getAmount())), simulate);
            if (n == 0) continue;
            moved += n;
            if (simulate) continue;
            v.cargo().extract(i, n, false);
            service.placed(v);
        }
        return moved;
    }

    /** Lo deja en la máquina o el cofre que tenga detrás; cuánto entró. */
    private int give(World w, Vehicle v, Player p, ItemStack s) {
        Vehicle o = service.hauler().at(v, Hauler.tail(w, v, SlotType.REAR, NEAR));
        if (o != null) {
            if (p == null ? !v.owner.equals(o.owner) && !api.trusts(o.owner, v.owner) : !service.arms().allows(p, o)) return 0;
            int n = o.cargo().insert(s, false);
            if (n > 0) service.changed(o);
            return n;
        }
        Block to = end(w, v, p, SlotType.REAR);
        return to == null ? 0 : api.chests().insert(BlockPos.of(to), s, false);
    }

    /** El cofre de ese extremo: pegado a la máquina o dejando el hueco de la cinta. */
    private Block end(World w, Vehicle v, Player p, SlotType at) {
        Block b = chest(v, p, Hauler.tail(w, v, at, NEAR));
        return b != null ? b : chest(v, p, Hauler.tail(w, v, at, FAR));
    }

    /** El cofre que hay ahí, a su altura, por encima o por debajo; null si no hay o no se puede tocar. */
    private Block chest(Vehicle v, Player p, Location l) {
        if (!l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return null;
        for (int dy : new int[] {0, 1, -1}) {
            Block b = l.getBlock().getRelative(0, dy, 0);
            Container box = service.arms().box(b);
            if (box != null && ready(b) && may(v, p, box)) return b;
        }
        return null;
    }

    boolean ready(Block b) { return api.chests().ready(BlockPos.of(b)) == ChestStore.Ready.YES; }

    /** Se pregunta una vez por cofre, con quien la encendió; si no está conectado, solo valen los que ya se le permitieron. */
    static boolean may(Vehicle v, Player p, Container box) {
        Block b = box.getBlock();
        if (v.granted.contains(b)) return true;
        if (p == null || v.refused.contains(b)) return false;
        boolean ok = Arms.opens(p, box);
        (ok ? v.granted : v.refused).add(b);
        return ok;
    }

    // --- Clasificar ---

    /** Lleva cada cosa de la bodega al cofre cercano que ya tenga de lo mismo; lo que no tiene sitio sale por detrás, si lleva cinta. */
    void sort(World w, Vehicle v, Player p, SlotType at, int now) {
        if (now % EVERY != 0) return;
        ModuleDef tool = v.module(at);
        Work work = tool.work();
        if (now >= v.homesAt) {
            v.homesAt = now + LOOK_AGAIN;
            v.homes = homes(w, v, p, work.boom());
        }
        long cost = (long) tool.stat("drain", 0) * EVERY;
        if (v.energy < cost) {
            v.status = "no_energy";
            return;
        }
        int left = per(tool.stat("rate", 1)), size = v.cargo().size(), kinds = 0;
        boolean moved = false, lost = false;
        for (int k = 0; k < size && kinds < KINDS && left > 0; k++) {
            v.sortAt = (v.sortAt + 1) % size;
            ItemStack s = v.cargo().get(v.sortAt);
            if (s.isEmpty()) continue;
            kinds++;
            int want = Math.min(left, s.getAmount()), in = 0;
            for (Block b : v.homes) {
                if (in >= want) break;
                if (ready(b) && api.chests().count(BlockPos.of(b), s::isSimilar) > 0) in += api.chests().insert(BlockPos.of(b), s.asQuantity(want - in), false);
            }
            if (in < want && v.speed == 0 && v.stats().has("outlet")) in += give(w, v, p, s.asQuantity(want - in));
            lost |= in == 0;
            if (in == 0) continue;
            v.cargo().extract(v.sortAt, in, false);
            left -= in;
            moved = true;
        }
        if (moved) {
            v.energy -= cost;
            service.placed(v);
        }
        v.status = moved ? "sorting" : lost ? "no_home" : "sorted";
        belts(w, v, p);
    }

    /** Los cofres a esa distancia que se pueden tocar, menos los de sus dos cintas. */
    private List<Block> homes(World w, Vehicle v, Player p, double reach) {
        Set<BlockPos> mine = new HashSet<>();
        for (SlotType end : new SlotType[] {SlotType.FRONT, SlotType.REAR}) {
            Block b = end(w, v, p, end);
            if (b != null) mine.addAll(api.chests().halves(BlockPos.of(b)));
        }
        List<Block> out = new ArrayList<>();
        int x0 = (int) Math.floor(v.x - reach) >> 4, x1 = (int) Math.floor(v.x + reach) >> 4, z0 = (int) Math.floor(v.z - reach) >> 4, z1 = (int) Math.floor(v.z + reach) >> 4;
        for (int cx = x0; cx <= x1; cx++) for (int cz = z0; cz <= z1; cz++) {
            if (!w.isChunkLoaded(cx, cz)) continue;
            for (BlockState s : w.getChunkAt(cx, cz).getTileEntities(b -> Math.abs(b.getX() + .5 - v.x) <= reach && Math.abs(b.getZ() + .5 - v.z) <= reach && Math.abs(b.getY() - v.y) <= reach, false)) {
                Block b = s.getBlock();
                Container box = out.size() < HOMES ? service.arms().box(b) : null;
                if (box != null && !mine.contains(BlockPos.of(b)) && ready(b) && api.chests().halves(BlockPos.of(b)).getFirst().equals(BlockPos.of(b)) && may(v, p, box)) out.add(b);
            }
        }
        return out;
    }
}
