package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.index.Withdraw.Why;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.pipe.NetChests.Found;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.StoreType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

/**
 * Sacar y guardar en los contenedores cargados de una red, sin decir de quién sale ni a quién llega. Quien llama guarda lo
 * suyo y termina con {@link ChestStore#endTick()}. Solo hilo principal.
 */
public final class NetMoves {
    /** Lo que no sirve para eso. */
    private static final int NO = -1;

    private final NetChests nets;
    private final ChestStore chests;
    private final Stacks stacks;

    public NetMoves(NetChests nets, ChestStore chests, Stacks stacks) {
        this.nets = nets;
        this.chests = chests;
        this.stacks = stacks;
    }

    /**
     * Saca hasta {@code want} de esos contenedores, por orden, para {@code to}.
     *
     * @param may se pregunta por cada mitad
     * @param out recibe cuánto salió de cada uno
     */
    public Withdraw.Result take(Device to, List<BlockPos> from, ItemStack what, int want, Predicate<BlockPos> may, ObjIntConsumer<BlockPos> out) {
        Map<BlockPos, Found> joined = new HashMap<>();
        for (Found f : nets.of(to)) joined.put(f.chest(), f);
        int moved = 0;
        Why why = Why.GONE;
        for (BlockPos chest : from) {
            if (moved == want) break;
            Why no = check(to, joined, chest, what, may);
            if (no != Why.OK) {
                why = no;
                continue;
            }
            int n = chests.remove(chest, what, want - moved);
            if (n == 0) continue;
            moved += n;
            out.accept(chest, n);
        }
        return new Withdraw.Result(moved, moved > 0 ? Why.OK : why);
    }

    private Why check(Device to, Map<BlockPos, Found> joined, BlockPos chest, ItemStack what, Predicate<BlockPos> may) {
        Found f = joined.get(chest);
        ChestStore.Ready ready = chests.ready(chest);
        if (ready == ChestStore.Ready.WAITING) return Why.WAITING;
        if (f == null || ready != ChestStore.Ready.YES || !nets.arrives(to, f, what)) return Why.CUT;
        return chests.halves(chest).stream().allMatch(may) ? Why.OK : Why.NO_PERMISSION;
    }

    /** @param holding dónde hay ya de algo, aunque sea de hace un segundo */
    public Putting putting(Device from, Predicate<BlockPos> may, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
        return new Putting(from, may, holding);
    }

    /** Un contenedor con sitio quizá, y por dónde va en el reparto. */
    private record Spot(Found found, Device store, Priority priority, int rank) {}

    /** Lo que ya se sabe en una vez, para no preguntarlo por cada pila. */
    public final class Putting {
        private final Device from;
        private final Predicate<BlockPos> may;
        private final Function<ItemStack, ? extends Collection<BlockPos>> holding;
        private final List<Found> found;
        private final Map<BlockPos, Boolean> allowed = new HashMap<>();
        /** Sin un hueco libre. */
        private final Set<BlockPos> full = new HashSet<>();
        private final Set<BlockPos> touched = new LinkedHashSet<>();
        private boolean denied;

        private Putting(Device from, Predicate<BlockPos> may, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
            this.from = from;
            this.may = may;
            this.holding = holding;
            this.found = nets.of(from);
        }

        /** Los que recibieron algo. */
        public Set<BlockPos> touched() { return Collections.unmodifiableSet(touched); }

        /** Si alguno no se pudo usar por no tener permiso. */
        public boolean denied() { return denied; }

        /** Antes la prioridad más alta; dentro de ella, el puesto y luego el más cercano. */
        private List<Spot> spots(ItemStack s) {
            Set<BlockPos> has = new HashSet<>(holding.apply(s));
            List<Spot> all = new ArrayList<>();
            for (Found f : found) {
                Device d = nets.store(f);
                int rank = rank(f, d, s, has.contains(f.chest()));
                if (rank != NO) all.add(new Spot(f, d, d == null ? Priority.LOW : ((StoreType) d.type).priority(d), rank));
            }
            all.sort(Comparator.comparing(Spot::priority).thenComparing(Spot::rank));
            return all;
        }

        private int rank(Found f, Device d, ItemStack s, boolean seen) {
            boolean chest = d == null || d.type instanceof ChestType;
            if (chest) return seen ? 3 : full.contains(f.chest()) ? NO : 4;
            boolean holds = ((StoreType) d.type).holds(d, s);
            if (d.type instanceof DriveType) return holds ? 1 : 2;
            return holds ? 0 : NO; // un cajón vacío no se estrena
        }

        /** Cuánto entró. */
        public int put(ItemStack s) {
            int left = s.getAmount();
            for (Spot to : spots(s)) {
                BlockPos at = to.found().chest();
                if (chests.ready(at) != ChestStore.Ready.YES || !nets.leaves(from, to.found(), s)) continue;
                if (!allowed.computeIfAbsent(at, k -> chests.halves(k).stream().allMatch(may))) {
                    denied = true;
                    continue;
                }
                int in = chests.insert(at, stacks.withAmount(s, left), false);
                left -= in;
                if (in > 0) touched.add(at);
                if (left == 0) break;
                if (to.rank() == 4 && (to.store() != null || !chests.linked(at))) full.add(at); // uno de otro plugin puede no querer solo esto
            }
            return s.getAmount() - left;
        }
    }
}
