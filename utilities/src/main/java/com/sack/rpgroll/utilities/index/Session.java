package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.pipe.NetChests.Found;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;

/** Lo que ve en un indexador alguien con su menú abierto: los cofres cargados que puede usar, leídos por tandas una y otra vez. */
public final class Session {
    private final Player player;
    private final Device indexer;
    private final Stock stock;
    private final NetChests nets;
    private final ChestStore chests;
    private final BiPredicate<Player, BlockPos> mayUse;
    private final Stacks stacks;
    private final LongSupplier clock;
    /** Lo que dijeron las protecciones: preguntarles por cientos de cofres cada segundo se notaría. Al sacar se vuelve a preguntar. */
    private final Map<BlockPos, Boolean> allowed = new HashMap<>();
    private Map<BlockPos, Found> known = Map.of();
    private StockReader reader;
    private int read;
    private boolean complete;

    public Session(Player player, Device indexer, Stock stock, NetChests nets, ChestStore chests, BiPredicate<Player, BlockPos> mayUse,
                   Stacks stacks, LongSupplier clock) {
        this.player = player;
        this.indexer = indexer;
        this.stock = stock;
        this.nets = nets;
        this.chests = chests;
        this.mayUse = mayUse;
        this.stacks = stacks;
        this.clock = clock;
    }

    /** Sigue leyendo, o empieza otra vuelta; si acaba de terminar una. */
    public boolean step(long nanos) {
        if (reader == null) {
            Map<BlockPos, Found> now = new LinkedHashMap<>();
            for (Found f : nets.of(indexer)) now.put(f.chest(), f);
            for (BlockPos p : known.keySet()) if (!now.containsKey(p)) stock.forget(p);
            known = now;
            read = 0;
            reader = new StockReader(List.copyOf(now.keySet()), this::contents, (p, has) -> stock.put(p, has, false), clock);
        }
        if (!reader.step(nanos)) return false;
        reader = null;
        complete = true;
        return true;
    }

    /** Null, y fuera de la suma, si no se puede leer o no es para quien mira. */
    private List<ItemStack> contents(BlockPos p) {
        read++;
        Found f = known.get(p);
        if (f == null || chests.ready(p) != ChestStore.Ready.YES
                || !allowed.computeIfAbsent(p, k -> chests.halves(k).stream().allMatch(half -> mayUse.test(player, half)))) {
            stock.forget(p);
            return null;
        }
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : chests.contents(p)) if (!stacks.empty(s) && nets.arrives(indexer, f, s)) out.add(s);
        return out;
    }

    /** Los que se acaban de tocar, sin esperar a la vuelta siguiente. */
    public void reread(Collection<BlockPos> touched) {
        for (BlockPos p : touched) {
            List<ItemStack> has = contents(p);
            if (has != null) stock.put(p, has, false);
        }
    }

    public Stock stock() { return stock; }

    /** Los que se suman, los más cercanos antes. */
    public List<BlockPos> chests() { return known.keySet().stream().filter(stock::knows).toList(); }

    /** Los que no caben en el máximo de un indexador. */
    public int left() { return nets.left(indexer); }

    /** Si ya se leyeron todos una vez. */
    public boolean complete() { return complete; }

    /** Cuántos lleva la vuelta de ahora, de {@link #total}. */
    public int read() { return Math.min(read, known.size()); }

    public int total() { return known.size(); }
}
