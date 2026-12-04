package com.sack.rpgroll.combat.integration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;

import java.lang.reflect.InvocationTargetException;
import java.util.Optional;
import java.util.UUID;

/** Quién es aliado: team o guild de RPGRoll-Guilds, o un equipo de scoreboard sin fuego amigo. */
public final class Allies {

    private Allies() {
    }

    public static boolean areAllies(Player a, Player b) {
        return sameScoreboardTeam(a, b) || sameGroup(a.getUniqueId(), b.getUniqueId());
    }

    private static boolean sameScoreboardTeam(Player a, Player b) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getEntityTeam(a);
        return team != null && !team.allowFriendlyFire() && team.hasEntity(b);
    }

    /** Por reflexión: Combat se vende sin Guilds y no debe compilar contra él. */
    private static boolean sameGroup(UUID a, UUID b) {

        if (!Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Guilds")) {
            return false;
        }
        try {
            Class<?> api = Class.forName("com.sack.rpgroll.guilds.GuildsAPI");
            return (boolean) api.getMethod("isReady").invoke(null)
                    && (shares(api.getMethod("getGuildManager").invoke(null), "findByMember", a, b)
                    || shares(api.getMethod("getTeamManager").invoke(null), "getTeam", a, b));
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    private static boolean shares(Object manager, String lookup, UUID a, UUID b)
            throws NoSuchMethodException, IllegalAccessException, InvocationTargetException {
        var method = manager.getClass().getMethod(lookup, UUID.class);
        return method.invoke(manager, a) instanceof Optional<?> first && first.isPresent()
                && first.equals(method.invoke(manager, b));
    }
}
