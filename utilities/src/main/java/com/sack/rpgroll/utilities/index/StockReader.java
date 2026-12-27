package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** Lee los cofres por tandas, para que cientos no se noten en un tick. */
public final class StockReader {
    private final List<BlockPos> chests;
    private final Function<BlockPos, List<ItemStack>> read;
    private final BiConsumer<BlockPos, List<ItemStack>> found;
    private final LongSupplier clock;
    private int next;

    /**
     * @param read  lo que tiene; null si ya no está
     * @param clock en nanosegundos
     */
    public StockReader(List<BlockPos> chests, Function<BlockPos, List<ItemStack>> read, BiConsumer<BlockPos, List<ItemStack>> found,
                       LongSupplier clock) {
        this.chests = chests;
        this.read = read;
        this.found = found;
        this.clock = clock;
    }

    /** Al menos uno, y más mientras no pase ese tiempo; si ya están todos. */
    public boolean step(long nanos) {
        long until = clock.getAsLong() + nanos;
        while (!done()) {
            BlockPos p = chests.get(next++);
            List<ItemStack> has = read.apply(p);
            if (has != null) found.accept(p, has);
            if (clock.getAsLong() >= until) break;
        }
        return done();
    }

    public boolean done() {
        return next >= chests.size();
    }
}
