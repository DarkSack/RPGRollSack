package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.extras.api.ExtrasAPI;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;

/** La sed y la stamina de RPGRoll-Extras. Antes de tocar esta clase hay que saber que está: importa las suyas. */
public final class ExtrasNeeds implements NutritionService.Needs {

    private static final String THIRST = "thirst";
    private static final String STAMINA = "stamina";

    /** Con Extras ya cargado: si tiene la sed encendida. Su API da 0 tanto si está vacía como si no existe. */
    public static boolean available() {
        File file = new File(Bukkit.getPluginManager().getPlugin("RPGRoll-Extras").getDataFolder(), "stats/thirst.yml");
        return ExtrasAPI.isReady() && file.isFile() && YamlConfiguration.loadConfiguration(file).getBoolean("enabled", true);
    }

    @Override
    public double thirst(Player player) {
        return ExtrasAPI.get().needs().get(player, THIRST);
    }

    @Override
    public void drink(Player player, double amount) {
        ExtrasAPI.get().needs().add(player, THIRST, amount);
    }

    @Override
    public void stamina(Player player, double amount) {
        ExtrasAPI.get().needs().add(player, STAMINA, amount);
    }
}
