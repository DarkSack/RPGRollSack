package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Lo que una bomba ve y toca del mundo; aparte para probarla sin servidor. Solo hilo principal. */
public interface PumpWorld {
    boolean loaded(BlockPos p);

    /** El material si es una fuente de líquido; si no, null. Solo con el chunk cargado. */
    Material source(BlockPos p);

    boolean online(UUID owner);

    /** Si el dueño puede romper ahí; falso si no está conectado. */
    boolean canBreak(UUID owner, BlockPos p);

    void remove(BlockPos p);

    PumpWorld BUKKIT = new PumpWorld() {
        private Block block(BlockPos p) {
            return Bukkit.getWorld(p.world()).getBlockAt(p.x(), p.y(), p.z());
        }

        @Override public boolean loaded(BlockPos p) {
            World w = Bukkit.getWorld(p.world());
            return w != null && w.isChunkLoaded(p.x() >> 4, p.z() >> 4);
        }

        /** Un bloque con agua dentro (una valla, un alga) no cuenta: su material no es el líquido. */
        @Override public Material source(BlockPos p) {
            Block b = block(p);
            return b.isLiquid() && b.getBlockData() instanceof Levelled l && l.getLevel() == 0 ? b.getType() : null;
        }

        @Override public boolean online(UUID owner) {
            return Bukkit.getPlayer(owner) != null;
        }

        @Override public boolean canBreak(UUID owner, BlockPos p) {
            Player player = Bukkit.getPlayer(owner);
            return player != null && Protection.canBreak(player, block(p));
        }

        @Override public void remove(BlockPos p) {
            block(p).setType(Material.AIR); // con física: el agua infinita se rellena sola
        }
    };
}
