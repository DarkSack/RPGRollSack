package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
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

    private final NetMoves moves;
    private final ChestStore chests;
    private final TerminalAccess rights;
    private final Stacks stacks;
    private final PlayerSaves saves;

    public Deposit(NetChests nets, ChestStore chests, TerminalAccess rights, Stacks stacks, PlayerSaves saves) {
        this.moves = new NetMoves(nets, chests, stacks);
        this.chests = chests;
        this.rights = rights;
        this.stacks = stacks;
        this.saves = saves;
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
        NetMoves.Putting trip = moves.putting(terminal, half -> rights.reaches(p, terminal, half), holding);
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
        Why why = left > 0 ? moved == 0 && trip.denied() ? Why.NO_PERMISSION : Why.FULL : moved == 0 ? Why.NOTHING : Why.OK;
        return new Result(moved, left, why, List.copyOf(trip.touched()));
    }
}
