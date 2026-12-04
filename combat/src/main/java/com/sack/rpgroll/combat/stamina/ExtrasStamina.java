package com.sack.rpgroll.combat.stamina;

import com.sack.rpgroll.extras.api.ExtrasAPI;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;

/**
 * La stamina de RPGRoll-Extras. Extras cobra un poco por cada golpe que hace daño ({@code consumption.attack});
 * como Combat cobra el ataque entero, ese cobro se repone al acabar el impacto.
 */
public final class ExtrasStamina implements StaminaPort {

    private static final String STAT = "stamina";

    /** Con Extras ya cargado: si tiene la stamina activada. Su API da 0 tanto si está vacía como si no existe. */
    public static boolean available() {
        var extras = Bukkit.getPluginManager().getPlugin("RPGRoll-Extras");
        File file = new File(extras.getDataFolder(), "stats/stamina.yml");
        return file.isFile() && YamlConfiguration.loadConfiguration(file).getBoolean("enabled", true)
                && ExtrasAPI.isReady();
    }

    @Override
    public double value(Player player) {
        return ExtrasAPI.get().needs().get(player, STAT);
    }

    @Override
    public void spend(Player player, double amount) {
        ExtrasAPI.get().needs().add(player, STAT, -amount);
    }

    @Override
    public void restore(Player player, double value) {
        ExtrasAPI.get().needs().set(player, STAT, value);
    }
}
