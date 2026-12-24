package com.sack.rpgroll.combat.stamina;

import org.bukkit.entity.Player;

/** De dónde sale la stamina de los ataques. */
public interface StaminaPort {

    /** Los ataques no gastan. */
    StaminaPort NONE = new StaminaPort() {
        @Override
        public double value(Player player) {
            return Double.MAX_VALUE;
        }

        @Override
        public void spend(Player player, double amount) {
        }
    };

    double value(Player player);

    void spend(Player player, double amount);

    /** Deja el valor que había antes de un golpe, si la fuente cobra los golpes por su cuenta. */
    default void restore(Player player, double value) {
    }

    default void forget(Player player) {
    }

    /** Cada tick del motor. */
    default void tick() {
    }
}
