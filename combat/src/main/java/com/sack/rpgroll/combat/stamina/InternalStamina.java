package com.sack.rpgroll.combat.stamina;

import com.sack.rpgroll.combat.config.CombatSettings;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/** Stamina propia, en memoria: para servidores sin RPGRoll-Extras. */
public final class InternalStamina implements StaminaPort {

    private final CombatSettings.Stamina settings;
    private final LongSupplier clock;
    private final BiConsumer<Player, Double> display;
    private final Map<UUID, StaminaPool> pools = new HashMap<>();

    /** @param display enseña al jugador lo que le queda tras gastar */
    public InternalStamina(CombatSettings.Stamina settings, LongSupplier clock, BiConsumer<Player, Double> display) {
        this.settings = settings;
        this.clock = clock;
        this.display = display;
    }

    private StaminaPool pool(Player player) {
        return pools.computeIfAbsent(player.getUniqueId(), id -> new StaminaPool(settings.max(),
                settings.regenPerSecond(), settings.regenDelayTicks()));
    }

    @Override
    public double value(Player player) {
        return pool(player).value(clock.getAsLong());
    }

    @Override
    public void spend(Player player, double amount) {
        pool(player).spend(amount, clock.getAsLong());
        display.accept(player, value(player));
    }

    @Override
    public void forget(Player player) {
        // Salir y volver a entrar no llena la stamina: solo se olvidan las que ya están llenas.
        long now = clock.getAsLong();
        pools.values().removeIf(pool -> pool.value(now) >= settings.max());
    }
}
