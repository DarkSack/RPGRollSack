package com.sack.rpgroll.dungeons.instance;

import org.bukkit.Server;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstanceWorldTest {

    /** Banco 26.1.2: un mundo FLAT sin ajustes da «No key layers in MapLike[{}]» en el log al crearlo. */
    @Test
    void flatWorldGetsItsLayers() {
        Server server = mock(Server.class);
        try (var bukkit = org.mockito.Mockito.mockStatic(org.bukkit.Bukkit.class)) {
            org.bukkit.UnsafeValues unsafe = mock(org.bukkit.UnsafeValues.class);
            when(unsafe.getMainLevelName()).thenReturn("world");
            bukkit.when(org.bukkit.Bukkit::getUnsafe).thenReturn(unsafe);
            check(server);
        }
    }

    private static void check(Server server) {
        WorldCreator creator = InstanceWorld.creator("rpgroll_instances");
        assertTrue(creator.type() != WorldType.FLAT || creator.generatorSettings().contains("\"layers\""),
                creator.generatorSettings());
    }
}
