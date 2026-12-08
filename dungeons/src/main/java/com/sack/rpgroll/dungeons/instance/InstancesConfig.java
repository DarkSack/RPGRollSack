package com.sack.rpgroll.dungeons.instance;

import org.bukkit.configuration.ConfigurationSection;

/**
 * {@code instances.yml}: dónde y cuántas instancias, y los plazos de reconexión y de retomar.
 *
 * @param plotSpacing       bloques entre orígenes de parcela
 * @param maxInstances      corridas instanciadas a la vez en todo el servidor
 * @param blocksPerTick     tope de bloques que escribe el pegado por tandas en cada tick
 * @param reconnectSeconds  tiempo para volver tras desconectarse
 * @param resumeMinutes     tiempo para retomar una corrida suspendida
 * @param keepInventory     al morir en el mundo de instancias no se suelta nada
 */
public record InstancesConfig(String world, int plotSpacing, int maxInstances, int blocksPerTick,
        int reconnectSeconds, int resumeMinutes, boolean keepInventory) {

    public static final String DEFAULT_WORLD = "rpgroll_instances";

    /** Valores del spec cuando falta la sección o una clave; los absurdos se corrigen a lo mínimo seguro. */
    public static InstancesConfig from(ConfigurationSection section) {

        if (section == null) {
            return new InstancesConfig(DEFAULT_WORLD, 1024, 8, 20000, 300, 30, true);
        }

        String world = section.getString("world", DEFAULT_WORLD);
        return new InstancesConfig(world == null || world.isBlank() ? DEFAULT_WORLD : world.trim(),
                Math.max(128, section.getInt("plot-spacing", 1024)),
                Math.max(1, section.getInt("max-instances", 8)),
                Math.max(100, section.getInt("blocks-per-tick", 20000)),
                Math.max(0, section.getInt("reconnect-seconds", 300)),
                Math.max(0, section.getInt("resume-minutes", 30)),
                section.getBoolean("keep-inventory", true));
    }
}
