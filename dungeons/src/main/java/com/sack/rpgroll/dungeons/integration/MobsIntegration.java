package com.sack.rpgroll.dungeons.integration;

import com.sack.rpgroll.mobs.MobsPlugin;
import com.sack.rpgroll.mobs.core.MobDefinition;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;

/**
 * Puente con RPGRoll-Mobs — a diferencia del resto de las integraciones
 * de este addon, esta es una dependencia dura (<code>depend</code> en
 * plugin.yml, no softdepend): sin Mobs instalado, Dungeons no tiene
 * forma de poblar salas de combate ni jefes.
 */
public final class MobsIntegration {

    private MobsIntegration() {
    }

    public static Optional<MobDefinition> resolveMob(String mobId) {
        return plugin().getMobManager().get(mobId);
    }

    public static Optional<LivingEntity> spawnMob(String mobId, Location location) {
        return resolveMob(mobId).flatMap(definition -> plugin().getEngine().spawnMob(definition, location));
    }

    /**
     * Con quién pelea cada criatura de una corrida ({@code null} si no es de ninguna).
     *
     * @return false si este RPGRoll-Mobs es anterior a las salas: las criaturas pelean como siempre
     */
    public static boolean rooms(Function<LivingEntity, Collection<Player>> fighters) {
        try {
            plugin().getEngine().addArena(fighters);
            return true;
        } catch (LinkageError older) {
            return false;
        }
    }

    /** Defiende ese sitio y vuelve a él si la alejan. Con un RPGRoll-Mobs anterior no hace nada. */
    public static void guard(LivingEntity mob, Location home, double radius) {
        try {
            plugin().getEngine().guard(mob, home, radius);
        } catch (LinkageError older) {
            // Se queda como estaba: persigue hasta donde llegue.
        }
    }

    private static MobsPlugin plugin() {

        var plugin = Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Mobs")
                ? Bukkit.getPluginManager().getPlugin("RPGRoll-Mobs")
                : null;

        if (!(plugin instanceof MobsPlugin mobsPlugin)) {
            throw new IllegalStateException("RPGRoll-Mobs no está disponible — es una dependencia dura de Dungeons.");
        }

        return mobsPlugin;
    }

}
