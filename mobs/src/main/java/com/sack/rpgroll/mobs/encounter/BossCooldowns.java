package com.sack.rpgroll.mobs.encounter;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.function.LongSupplier;

/** Espera de cada jugador con cada jefe, guardada en el jugador como la hora en que acaba. */
public class BossCooldowns {

    private final LongSupplier clock;

    public BossCooldowns(LongSupplier clock) {
        this.clock = clock;
    }

    /** Milisegundos que le quedan; 0 si puede. */
    public long left(Player player, EncounterDefinition altar) {
        Long until = player.getPersistentDataContainer().get(key(altar), PersistentDataType.LONG);
        return until == null ? 0 : Math.max(0, until - clock.getAsLong());
    }

    public void start(Player player, EncounterDefinition altar) {
        player.getPersistentDataContainer().set(key(altar), PersistentDataType.LONG,
                clock.getAsLong() + altar.playerCooldownMillis());
    }

    private static NamespacedKey key(EncounterDefinition altar) {
        return new NamespacedKey("rpgroll-mobs",
                "boss_" + altar.id().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
    }

}
