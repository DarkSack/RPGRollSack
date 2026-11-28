package com.sack.rpgroll.traps.turret;

import com.sack.rpgroll.traps.access.Allies;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Quién puede abrir y reabastecer una torreta.
 * <p>
 * El dueño siempre; sus compañeros de team o de guild también, para que una
 * defensa comunitaria no dependa de que su dueño esté conectado; y un admin,
 * que lo necesita para mantenimiento.
 * <p>
 * RPGRoll-Guilds es dependencia blanda: si no está instalado, la
 * comprobación cae limpiamente a "solo el dueño" en vez de fallar.
 */
public final class TurretAccess {

    private static final String ADMIN_PERMISSION = "rpgrolltraps.admin.*";

    private TurretAccess() {
    }

    /**
     * ¿Cuenta como aliado de la torreta? El dueño y quienes comparten su
     * team o guild. Sin RPGRoll-Guilds, solo el dueño.
     * <p>
     * No se usa {@link #canManage} para esto a propósito: un admin puede
     * administrar cualquier torreta, pero eso no lo vuelve aliado de todas
     * — si no, ningún admin podría probar una torreta anti-jugador.
     */
    public static boolean isAlly(Player player, PlacedTurret placed) {

        UUID owner = placed.owner();

        if (owner == null) {
            return false;
        }

        return owner.equals(player.getUniqueId()) || Allies.sameTeamOrGuild(player.getUniqueId(), owner);
    }

    public static boolean canManage(Player player, PlacedTurret placed) {

        if (player.hasPermission(ADMIN_PERMISSION)) {
            return true;
        }

        UUID owner = placed.owner();

        if (owner == null) {
            // Colocada por comando, sin dueño: solo admin.
            return false;
        }

        if (owner.equals(player.getUniqueId())) {
            return true;
        }

        return Allies.sameTeamOrGuild(player.getUniqueId(), owner);
    }

}
