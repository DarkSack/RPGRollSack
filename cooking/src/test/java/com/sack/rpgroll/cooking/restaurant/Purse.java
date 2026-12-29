package com.sack.rpgroll.cooking.restaurant;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Una economía de mentira: todos empiezan con 100. */
public final class Purse implements Money {

    public final Map<UUID, Double> money = new HashMap<>();
    public boolean available = true;

    public double of(Player player) {
        return money.getOrDefault(player.getUniqueId(), 100.0);
    }

    @Override
    public boolean available() {
        return available;
    }

    @Override
    public boolean take(Player player, double amount) {
        if (of(player) < amount) {
            return false;
        }
        money.put(player.getUniqueId(), of(player) - amount);
        return true;
    }

    @Override
    public boolean give(UUID player, double amount) {
        money.merge(player, 100 + amount, (a, b) -> a + amount);
        return true;
    }

    @Override
    public String format(double amount) {
        return "$" + amount;
    }
}
