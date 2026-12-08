package com.sack.rpgroll.dungeons.engine;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * Dónde estaba el jugador antes de entrar, guardado en el propio jugador: si el servidor se cae o la corrida
 * acaba mientras está en la pantalla de muerte, al volver no se queda encerrado en la mazmorra.
 */
public final class ReturnPoint {

    private static final NamespacedKey KEY = new NamespacedKey("rpgroll-dungeons", "return");

    private ReturnPoint() {
    }

    public static void save(Player player) {
        Location at = player.getLocation();
        player.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, String.join(";",
                at.getWorld().getName(), String.valueOf(at.getX()), String.valueOf(at.getY()),
                String.valueOf(at.getZ()), String.valueOf(at.getYaw()), String.valueOf(at.getPitch())));
    }

    public static void clear(Player player) {
        player.getPersistentDataContainer().remove(KEY);
    }

    /** @return el punto de vuelta que quedó sin usar, o null si no hay o su mundo no está cargado */
    public static Location pending(Player player) {

        String saved = player.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (saved == null) {
            return null;
        }

        String[] parts = saved.split(";");
        World world = Bukkit.getWorld(parts[0]);

        return world == null ? null : new Location(world, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                Double.parseDouble(parts[3]), Float.parseFloat(parts[4]), Float.parseFloat(parts[5]));
    }
}
