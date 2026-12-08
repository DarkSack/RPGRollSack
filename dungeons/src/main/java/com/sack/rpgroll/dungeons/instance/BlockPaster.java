package com.sack.rpgroll.dungeons.instance;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntConsumer;

/**
 * Escribe un {@link PastePlan} repartido entre ticks, {@code blocksPerTick} bloques por tick, sin física. Mientras
 * dura, los chunks que toca quedan cargados con un ticket del plugin.
 */
public final class BlockPaster {

    /** Un pegado en curso. */
    public interface Job {

        /** Lo para donde va; no llama a {@code done}. */
        void cancel();

        boolean finished();
    }

    private final Plugin plugin;
    private final int blocksPerTick;

    public BlockPaster(Plugin plugin, int blocksPerTick) {
        this.plugin = plugin;
        this.blocksPerTick = Math.max(1, blocksPerTick);
    }

    /**
     * @param percent avisa del avance (0..100) cuando cambia
     * @param done    al escribir el último bloque, en el hilo principal
     */
    public Job paste(World world, int ox, int oy, int oz, PastePlan plan, IntConsumer percent, Runnable done) {

        Run run = new Run(world, ox, oy, oz, plan, percent, done);
        run.task = Bukkit.getScheduler().runTaskTimer(plugin, run, 1L, 1L);
        return run;
    }

    private final class Run implements Runnable, Job {

        private final World world;
        private final int ox;
        private final int oy;
        private final int oz;
        private final PastePlan plan;
        private final IntConsumer percent;
        private final Runnable done;
        private final Set<Long> tickets = new HashSet<>();
        private final BlockData air = Material.AIR.createBlockData();
        private BukkitTask task;
        private boolean finished;
        private int lastPercent = -1;

        Run(World world, int ox, int oy, int oz, PastePlan plan, IntConsumer percent, Runnable done) {
            this.world = world;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.plan = plan;
            this.percent = percent;
            this.done = done;
        }

        @Override
        public void run() {

            for (PastePlan.Write w : plan.next(blocksPerTick)) {
                int x = ox + w.x();
                int y = oy + w.y();
                int z = oz + w.z();
                if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                    continue;
                }
                hold(x >> 4, z >> 4);
                if (w.tile() != null) {
                    BlockState state = w.tile().copy(new Location(world, x, y, z));
                    state.setBlockData(w.data());
                    state.update(true, false);
                } else {
                    world.getBlockAt(x, y, z).setBlockData(w.data() == null ? air : w.data(), false);
                }
            }

            int now = plan.total() == 0 ? 100 : (int) (100L * plan.written() / plan.total());
            if (now != lastPercent) {
                lastPercent = now;
                percent.accept(now);
            }

            if (plan.done()) {
                stop();
                done.run();
            }
        }

        private void hold(int cx, int cz) {
            if (tickets.add(((long) cx << 32) ^ (cz & 0xffffffffL))) {
                world.addPluginChunkTicket(cx, cz, plugin);
            }
        }

        private void stop() {
            finished = true;
            if (task != null) {
                task.cancel();
            }
            for (long key : tickets) {
                world.removePluginChunkTicket((int) (key >> 32), (int) key, plugin);
            }
            tickets.clear();
        }

        @Override
        public void cancel() {
            if (!finished) {
                stop();
            }
        }

        @Override
        public boolean finished() {
            return finished;
        }
    }
}
