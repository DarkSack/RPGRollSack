package com.sack.rpgroll.utilities.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/** Busca a un jugador por nombre o UUID, haya entrado o no desde el arranque. */
public final class Players {
    private Players() { }

    /**
     * La caché de nombres primero; en 26.3 no tiene a quien no ha entrado desde el arranque, así que luego se
     * recorren los jugadores con datos guardados (lee sus archivos: solo para comandos, no en cada tick).
     *
     * @return el jugador, o {@code null} si nadie con ese nombre o UUID ha jugado aquí
     */
    public static OfflinePlayer find(String nameOrId) {
        UUID id = uuid(nameOrId);
        if (id != null) {
            OfflinePlayer p = Bukkit.getOfflinePlayer(id);
            return p.isOnline() || p.hasPlayedBefore() ? p : null;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(nameOrId);
        if (cached != null) return cached;
        for (OfflinePlayer p : Bukkit.getOfflinePlayers()) {
            if (nameOrId.equalsIgnoreCase(p.getName())) return p;
        }
        return null;
    }

    private static UUID uuid(String text) {
        try {
            return text.length() == 36 ? UUID.fromString(text) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
