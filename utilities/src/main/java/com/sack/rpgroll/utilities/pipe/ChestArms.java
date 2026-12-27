package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.chest.ChestWatch;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.block.Block;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Redibuja las tuberías que tocan un cofre que aparece o se va, y avisa a los indexadores. */
public final class ChestArms implements ChestWatch {
    private final ChunkIndex index;
    private final Consumer<BlockPos> draw;
    private final Runnable forget;
    private final Predicate<Block> chest;

    /**
     * @param draw   redibuja esa posición y sus vecinas en la vuelta siguiente
     * @param forget los indexadores vuelven a mirar sus cofres
     */
    public ChestArms(ChunkIndex index, Consumer<BlockPos> draw, Runnable forget, Predicate<Block> chest) {
        this.index = index;
        this.draw = draw;
        this.forget = forget;
        this.chest = chest;
    }

    @Override public void changed(Block b) {
        if (!chest.test(b)) return;
        draw.accept(BlockPos.of(b));
        forget.run();
    }

    @Override public void loaded(ChunkKey k) {
        boolean any = false;
        for (int[] side : List.of(new int[]{1, 0}, new int[]{-1, 0}, new int[]{0, 1}, new int[]{0, -1})) {
            for (Device d : index.in(new ChunkKey(k.world(), k.cx() + side[0], k.cz() + side[1]))) {
                BlockPos toward = new BlockPos(k.world(), d.pos.x() - side[0], d.pos.y(), d.pos.z() - side[1]);
                if (!toward.chunk().equals(k) || !Pipes.reachesChests(d)) continue;
                draw.accept(d.pos);
                any = true;
            }
        }
        if (any) forget.run();
    }
}
