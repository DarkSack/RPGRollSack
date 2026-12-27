package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Cargar y soltar chunks; aparte para probar sin servidor. */
public interface ChunkLoads {
    boolean exists(String world);

    /** Lo carga si hace falta y lo mantiene; no se pide otra vez hasta soltarlo. */
    CompletableFuture<Void> hold(ChunkKey k);

    void release(ChunkKey k);

    /** Con los tiques de chunk del plugin. Uno que no se ha generado no se genera: ahí no puede haber un cofre. */
    static ChunkLoads bukkit(Plugin plugin) {
        Set<ChunkKey> held = new HashSet<>();
        return new ChunkLoads() {
            @Override public boolean exists(String world) { return Bukkit.getWorld(world) != null; }

            @Override public CompletableFuture<Void> hold(ChunkKey k) {
                held.add(k);
                return Bukkit.getWorld(k.world()).getChunkAtAsync(k.cx(), k.cz(), false).thenAccept(c -> { // en el hilo principal
                    if (c != null && held.contains(k)) c.addPluginChunkTicket(plugin);
                });
            }

            @Override public void release(ChunkKey k) {
                World w = Bukkit.getWorld(k.world());
                if (held.remove(k) && w != null) w.removePluginChunkTicket(k.cx(), k.cz(), plugin);
            }
        };
    }
}
