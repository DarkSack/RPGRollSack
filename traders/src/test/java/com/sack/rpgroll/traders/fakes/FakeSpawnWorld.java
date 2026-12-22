package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.spawn.SpawnContext;
import com.sack.rpgroll.traders.spawn.SpawnWorld;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Un mundo con sus cuerpos en memoria. */
public final class FakeSpawnWorld implements SpawnWorld {

    /** Entidad → con qué cuerpo se creó. */
    public final Map<UUID, String> entities = new LinkedHashMap<>();
    /** Entidad → el nombre que lleva encima. */
    public final Map<UUID, String> names = new LinkedHashMap<>();
    public final List<String> announced = new ArrayList<>();
    public final List<Near> players = new ArrayList<>();
    public SpawnContext context;
    public boolean loaded = true;
    public boolean cancel;
    /** Cuántas veces se ha intentado crear un cuerpo. */
    public int tries;

    @Override
    public boolean chunkLoaded(TraderInstance i) {
        return loaded && !i.world().equals("borrado");
    }

    @Override
    public boolean alive(UUID entity) {
        return entities.containsKey(entity);
    }

    @Override
    public Optional<UUID> create(TraderDef trader, TraderInstance i) {
        tries++;
        if (cancel) {
            return Optional.empty();
        }
        UUID id = UUID.randomUUID();
        entities.put(id, trader.body().toString());
        names.put(id, trader.displayName());
        return Optional.of(id);
    }

    @Override
    public void remove(UUID entity) {
        entities.remove(entity);
        names.remove(entity);
    }

    @Override
    public void refresh(UUID entity) {
    }

    @Override
    public List<Near> players(int radius) {
        return players;
    }

    @Override
    public SpawnContext context(Player player, int radius) {
        return context;
    }

    @Override
    public void announce(TraderDef trader, TraderInstance i, boolean appears, SpawnSettings settings) {
        announced.add((appears ? "+" : "-") + trader.id());
    }
}
