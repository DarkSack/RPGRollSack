package com.sack.rpgroll.dungeons.instance;

import org.bukkit.GameRules;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

/** El mundo de las parcelas. No es para jugar fuera de una corrida. */
public final class InstanceWorld {

    private InstanceWorld() {
    }

    /** FLAT con los ajustes del preset «El vacío»: sin ellos el servidor registra «No key layers» al crearlo. */
    static WorldCreator creator(String name) {
        return new WorldCreator(name).generator(new VoidGenerator()).type(WorldType.FLAT).generateStructures(false)
                .generatorSettings("{\"layers\":[{\"block\":\"minecraft:air\",\"height\":1}],"
                        + "\"biome\":\"minecraft:the_void\"}");
    }

    /** Lo carga, o lo crea vacío si no existe. Se llama en {@code onEnable}, antes de que entre nadie. */
    public static World ensure(Server server, InstancesConfig config) {

        World world = server.getWorld(config.world());
        if (world == null) {
            world = server.createWorld(creator(config.world()));
        }
        if (world == null) {
            return null;
        }

        world.setSpawnFlags(false, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.KEEP_INVENTORY, config.keepInventory());
        return world;
    }
}
