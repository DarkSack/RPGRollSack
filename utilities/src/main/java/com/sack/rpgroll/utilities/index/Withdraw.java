package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.store.Pockets;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Pasa objetos de los cofres al inventario de quien los pide. Solo hilo principal. */
public final class Withdraw {
    /** GONE: ya no hay de eso. CUT: el cofre dejó de estar unido, o eso ya no puede llegar. */
    public enum Why { OK, GONE, FULL, NO_PERMISSION, CUT, WAITING }

    /** @param why OK si salió algo, aunque fuera menos */
    public record Result(int moved, Why why) {}

    private final NetChests nets;
    private final ChestStore chests;
    private final TerminalAccess rights;
    private final Stacks stacks;
    private final Function<ItemStack, String> name;
    private final AuditLog audit;
    private final PlayerSaves saves;

    /**
     * @param name  cómo se apunta un objeto en la auditoría
     * @param saves guarda a quien saca algo
     */
    public Withdraw(NetChests nets, ChestStore chests, TerminalAccess rights, Stacks stacks, Function<ItemStack, String> name,
                    AuditLog audit, PlayerSaves saves) {
        this.nets = nets;
        this.chests = chests;
        this.rights = rights;
        this.stacks = stacks;
        this.name = name;
        this.audit = audit;
        this.saves = saves;
    }

    /** Saca hasta {@code amount}, lo que quepa, de esos cofres por orden. Todo se mira otra vez: el menú pudo quedarse viejo. */
    public Result take(Player p, Device indexer, List<BlockPos> from, ItemStack what, int amount) {
        if (!rights.may(p, indexer, TerminalAccess.Right.TAKE)) return new Result(0, Why.NO_PERMISSION);
        int want = Math.min(amount, room(p, what));
        if (want <= 0) return new Result(0, Why.FULL);
        Map<BlockPos, NetChests.Found> joined = new HashMap<>();
        for (NetChests.Found f : nets.of(indexer)) joined.put(f.chest(), f);
        int moved = 0;
        Why why = Why.GONE;
        for (BlockPos chest : from) {
            if (moved == want) break;
            Why no = check(p, indexer, joined, chest, what);
            if (no != Why.OK) {
                why = no;
                continue;
            }
            int out = chests.remove(chest, what, want - moved);
            if (out == 0) continue;
            moved += out;
            audit.record(p.getName(), "indexer.take", chest.toString(), out + " " + name.apply(what));
        }
        if (moved == 0) return new Result(0, why);
        chests.endTick(); // un clic llega fuera de la vuelta de las tuberías: el cofre no puede guardarse sin su marca
        Pockets.give(p, what, moved, stacks);
        saves.touch(p);
        return new Result(moved, Why.OK);
    }

    private Why check(Player p, Device indexer, Map<BlockPos, NetChests.Found> joined, BlockPos chest, ItemStack what) {
        NetChests.Found f = joined.get(chest);
        ChestStore.Ready ready = chests.ready(chest);
        if (ready == ChestStore.Ready.WAITING) return Why.WAITING;
        if (f == null || ready != ChestStore.Ready.YES || !nets.arrives(indexer, f, what)) return Why.CUT;
        return chests.halves(chest).stream().allMatch(half -> rights.reaches(p, indexer, half)) ? Why.OK : Why.NO_PERMISSION;
    }

    /** Cuánto cabe, sin contar la armadura ni la otra mano. */
    public int room(Player p, ItemStack what) {
        return Pockets.room(p, what, stacks);
    }

    /** Si lo que sacó ya está en su archivo. */
    public boolean saved(Player p) {
        return saves.saved(p);
    }
}
