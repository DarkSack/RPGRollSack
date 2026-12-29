package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.cooking.chef.ChefMoney;
import org.bukkit.entity.Player;

import java.util.UUID;

/** El dinero de los jugadores. */
public interface Money {

    /** El de Vault. */
    Money VAULT = new Money() {
        @Override
        public boolean available() {
            return ChefMoney.available();
        }

        @Override
        public boolean take(Player player, double amount) {
            return ChefMoney.take(player, amount);
        }

        @Override
        public boolean give(UUID player, double amount) {
            return ChefMoney.give(player, amount);
        }

        @Override
        public String format(double amount) {
            return ChefMoney.format(amount);
        }
    };

    /** Sin economía no se cobra. */
    boolean available();

    boolean take(Player player, double amount);

    /** Esté conectado o no. */
    boolean give(UUID player, double amount);

    String format(double amount);
}
