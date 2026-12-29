package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.pipe.NetChests.Found;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Lo contrario de {@link Withdraw}: del inventario de quien usa una terminal a los contenedores cargados de su red. Solo hilo principal. */
public final class Deposit {
    public enum Why { OK, FULL, NO_PERMISSION, NOTHING }

    /**
     * @param why     OK si no quedó nada
     * @param left    lo que se quedó en el inventario de lo que se quería guardar
     * @param touched los que recibieron algo
     */
    public record Result(int moved, int left, Why why, List<BlockPos> touched) {}

    private static final int FIRST = 9;
    private static final int END = 36;
    /** Lo que no sirve para eso. */
    private static final int NO = -1;

    private final NetChests nets;
    private final ChestStore chests;
    private final TerminalAccess rights;
    private final Stacks stacks;
    private final PlayerSaves saves;

    public Deposit(NetChests nets, ChestStore chests, TerminalAccess rights, Stacks stacks, PlayerSaves saves) {
        this.nets = nets;
        this.chests = chests;
        this.rights = rights;
        this.stacks = stacks;
        this.saves = saves;
    }

    /** Un contenedor con sitio quizá, y por dónde va en el reparto. */
    private record Spot(Found found, Device store, Priority priority, int rank) {}

    /** Lo que ya se sabe en un clic, para no preguntarlo por cada pila. */
    private final class Trip {
        final Player player;
        final Device terminal;
        final Function<ItemStack, ? extends Collection<BlockPos>> holding;
        final List<Found> found;
        final Map<BlockPos, Boolean> allowed = new HashMap<>();
        /** Sin un hueco libre. */
        final Set<BlockPos> full = new HashSet<>();
        final Set<BlockPos> touched = new LinkedHashSet<>();
        boolean denied;

        Trip(Player player, Device terminal, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
            this.player = player;
            this.terminal = terminal;
            this.holding = holding;
            this.found = nets.of(terminal);
        }

        /** Antes la prioridad más alta; dentro de ella, el puesto y luego el más cercano. */
        List<Spot> spots(ItemStack s) {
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

        int put(ItemStack s) {
            int left = s.getAmount();
            for (Spot to : spots(s)) {
                BlockPos at = to.found().chest();
                if (chests.ready(at) != ChestStore.Ready.YES || !nets.leaves(terminal, to.found(), s)) continue;
                if (!allowed.computeIfAbsent(at, k -> chests.halves(k).stream().allMatch(half -> rights.reaches(player, terminal, half)))) {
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

    /** Guarda hasta {@code amount} de esa casilla. @param holding dónde hay ya de algo, aunque sea de hace un segundo */
    public Result put(Player p, Device terminal, int slot, int amount, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
        return move(p, terminal, slot, slot + 1, amount, holding);
    }

    /** Todo menos la barra, la armadura y la otra mano. */
    public Result all(Player p, Device terminal, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
        return move(p, terminal, FIRST, END, Integer.MAX_VALUE, holding);
    }

    private Result move(Player p, Device terminal, int from, int to, int amount, Function<ItemStack, ? extends Collection<BlockPos>> holding) {
        if (!TerminalAccess.terminal(terminal) || !rights.may(p, terminal, Right.PUT)) return new Result(0, 0, Why.NO_PERMISSION, List.of());
        Trip trip = new Trip(p, terminal, holding);
        int moved = 0;
        int left = 0;
        for (int i = from; i < to; i++) {
            ItemStack has = p.getInventory().getItem(i);
            if (stacks.empty(has)) continue;
            ItemStack s = stacks.withAmount(has, Math.min(amount, has.getAmount()));
            int in = trip.put(s);
            left += s.getAmount() - in;
            if (in == 0) continue;
            moved += in;
            p.getInventory().setItem(i, in == has.getAmount() ? stacks.air() : stacks.withAmount(has, has.getAmount() - in));
            saves.moved(p, terminal, s, in);
        }
        if (moved > 0) chests.endTick(); // como al sacar: el cofre no puede guardarse sin su marca
        Why why = left > 0 ? moved == 0 && trip.denied ? Why.NO_PERMISSION : Why.FULL : moved == 0 ? Why.NOTHING : Why.OK;
        return new Result(moved, left, why, List.copyOf(trip.touched));
    }
}
