package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

/** Lo que la aparición necesita del servidor. */
public interface SpawnWorld {

    /**
     * Un jugador al que se le puede aparecer alguien; {@code context} y {@code camp} se calculan solo si hace falta.
     *
     * @param camp ¿tiene un campamento encendido a esos bloques?
     */
    record Near(UUID player, String world, int x, int y, int z, Supplier<SpawnContext> context, Terrain terrain,
                IntPredicate camp) {
    }

    boolean chunkLoaded(TraderInstance instance);

    boolean alive(UUID entity);

    /** Vacío si el cuerpo lo pone un NPC o si otro plugin canceló la aparición. */
    Optional<UUID> create(TraderDef trader, TraderInstance instance);

    void remove(UUID entity);

    void refresh(UUID entity);

    /** @param radius hasta dónde se miran las estructuras */
    List<Near> players(int radius);

    SpawnContext context(Player player, int radius);

    void announce(TraderDef trader, TraderInstance instance, boolean appears, SpawnSettings settings);
}
