package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;

import java.util.function.Consumer;

/**
 * Criaturas que nacen con el terreno: shulkers de las ciudades del End, illagers de las mansiones, piglins de los
 * bastiones. Paper las mete en el chunk sin {@code CreatureSpawnEvent}; aquí entran con el motivo {@code CHUNK_GEN}.
 */
public class GeneratedMobs implements Listener {

    private final SpawnRuleEngine spawns;
    private final Consumer<Runnable> nextTick;

    public GeneratedMobs(SpawnRuleEngine spawns, Consumer<Runnable> nextTick) {
        this.spawns = spawns;
        this.nextTick = nextTick;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {

        if (!event.isNewChunk()) {
            return;
        }

        // Paper carga las entidades aparte del chunk: en el evento todavía pueden no estar.
        Chunk chunk = event.getChunk();
        nextTick.accept(() -> {
            if (!chunk.isLoaded() || !chunk.isEntitiesLoaded()) {
                return;
            }
            for (Entity entity : chunk.getEntities()) {
                if (entity instanceof LivingEntity living) {
                    spawns.onGenerated(living);
                }
            }
        });
    }
}
