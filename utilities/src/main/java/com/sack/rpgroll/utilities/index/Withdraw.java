package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.pipe.NetChests;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** Pasa objetos de los cofres al inventario de quien los pide. Solo hilo principal. */
public final class Withdraw {
    /** GONE: ya no hay de eso. CUT: el cofre dejó de estar unido, o eso ya no puede llegar. */
    public enum Why { OK, GONE, FULL, NO_PERMISSION, CUT, WAITING }

    /** @param why OK si salió algo, aunque fuera menos */
    public record Result(int moved, Why why) {}

    private final NetChests nets;
    private final ChestStore chests;
    private final BiPredicate<Player, BlockPos> mayUse;
    private final Stacks stacks;
    private final Function<ItemStack, String> name;
    private final AuditLog audit;
    private final Runnable flush;
    private final Set<Player> unsaved = new LinkedHashSet<>();

    /**
     * @param name  cómo se apunta un objeto en la auditoría
     * @param flush manda a la base la cuenta de los cofres
     */
    public Withdraw(NetChests nets, ChestStore chests, BiPredicate<Player, BlockPos> mayUse, Stacks stacks, Function<ItemStack, String> name,
                    AuditLog audit, Runnable flush) {
        this.nets = nets;
        this.chests = chests;
        this.mayUse = mayUse;
        this.stacks = stacks;
        this.name = name;
        this.audit = audit;
        this.flush = flush;
    }

    /** Saca hasta {@code amount}, lo que quepa, de esos cofres por orden. Todo se mira otra vez: el menú pudo quedarse viejo. */
    public Result take(Player p, Device indexer, List<BlockPos> from, ItemStack what, int amount) {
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
        give(p.getInventory(), what, moved);
        unsaved.add(p);
        return new Result(moved, Why.OK);
    }

    private Why check(Player p, Device indexer, Map<BlockPos, NetChests.Found> joined, BlockPos chest, ItemStack what) {
        NetChests.Found f = joined.get(chest);
        ChestStore.Ready ready = chests.ready(chest);
        if (ready == ChestStore.Ready.WAITING) return Why.WAITING;
        if (f == null || ready != ChestStore.Ready.YES || !nets.arrives(indexer, f, what)) return Why.CUT;
        return chests.halves(chest).stream().allMatch(half -> mayUse.test(p, half)) ? Why.OK : Why.NO_PERMISSION;
    }

    /** Cuánto cabe, sin contar la armadura ni la otra mano. */
    public int room(Player p, ItemStack what) {
        int max = stacks.maxStack(what);
        int out = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (stacks.empty(s)) out += max;
            else if (stacks.similar(s, what)) out += Math.max(0, max - s.getAmount());
        }
        return out;
    }

    private void give(PlayerInventory inv, ItemStack what, int amount) {
        int max = stacks.maxStack(what);
        ItemStack[] has = inv.getStorageContents();
        int left = amount;
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < has.length && left > 0; i++) {
                if (stacks.empty(has[i]) != empty || !empty && !stacks.similar(has[i], what)) continue;
                int there = empty ? 0 : has[i].getAmount();
                int in = Math.min(left, max - there);
                if (in <= 0) continue;
                inv.setItem(i, stacks.withAmount(what, there + in));
                left -= in;
            }
        }
    }

    /**
     * Una vez por segundo: guarda a los que sacaron algo, justo después de mandar la cuenta de los cofres. Así una caída solo
     * puede separar lo de ese segundo.
     */
    public void second() {
        if (unsaved.isEmpty()) return;
        flush.run();
        unsaved.stream().filter(Player::isConnected).forEach(Player::saveData); // al que salió lo guardó el servidor
        unsaved.clear();
    }

    /** Si lo que sacó ya está en su archivo. */
    public boolean saved(Player p) {
        return !unsaved.contains(p);
    }
}
