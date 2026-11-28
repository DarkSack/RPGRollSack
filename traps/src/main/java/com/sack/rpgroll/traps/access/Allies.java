package com.sack.rpgroll.traps.access;

import org.bukkit.Bukkit;

import java.util.UUID;

/** Aliados de un dueño: team o guild, vía RPGRoll-Guilds (dependencia blanda). */
public final class Allies {

    private Allies() {
    }

    /** El mismo jugador, o quien comparte su team o guild. */
    public static boolean isAlly(UUID owner, UUID other) {
        return owner.equals(other) || sameTeamOrGuild(other, owner);
    }

    /**
     * Se resuelve por reflexión sobre la API de Guilds a propósito: así
     * Traps no necesita compilar contra ese módulo, y quien compre Traps sin
     * Guilds no ve ningún error — simplemente no hay acceso compartido.
     */
    public static boolean sameTeamOrGuild(UUID player, UUID owner) {

        if (!Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Guilds")) {
            return false;
        }

        try {
            Class<?> api = Class.forName("com.sack.rpgroll.guilds.GuildsAPI");

            if (!(boolean) api.getMethod("isReady").invoke(null)) {
                return false;
            }

            return sameGroup(api.getMethod("getGuildManager").invoke(null), "findByMember", player, owner)
                    || sameGroup(api.getMethod("getTeamManager").invoke(null), "getTeam", player, owner);

        } catch (ReflectiveOperationException | ClassCastException e) {
            // La API cambió o no está: se degrada a solo el dueño.
            return false;
        }
    }

    /** ¿El lookup devuelve el mismo grupo para ambos jugadores? */
    private static boolean sameGroup(Object manager, String method, UUID player, UUID owner)
            throws ReflectiveOperationException {

        var lookup = manager.getClass().getMethod(method, UUID.class);

        Object a = lookup.invoke(manager, player);
        Object b = lookup.invoke(manager, owner);

        if (!(a instanceof java.util.Optional<?> first) || !(b instanceof java.util.Optional<?> second)) {
            return false;
        }

        return first.isPresent() && second.isPresent() && first.get().equals(second.get());
    }

}
