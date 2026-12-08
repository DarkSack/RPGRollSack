package com.sack.rpgroll.dungeons.instance;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InstancesConfigTest {

    @Test
    void defaultsMatchSpec() {
        assertEquals(new InstancesConfig("rpgroll_instances", 1024, 8, 20000, 300, 30, true),
                InstancesConfig.from(null));
        assertEquals(InstancesConfig.from(null), InstancesConfig.from(new YamlConfiguration()));
    }

    @Test
    void readsEveryValue() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                world: mazmorras
                plot-spacing: 2048
                max-instances: 3
                blocks-per-tick: 5000
                reconnect-seconds: 60
                resume-minutes: 10
                keep-inventory: false
                """);

        assertEquals(new InstancesConfig("mazmorras", 2048, 3, 5000, 60, 10, false), InstancesConfig.from(yaml));
    }

    @Test
    void nonsenseValuesFallBackToSafeOnes() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                world: ""
                plot-spacing: 10
                max-instances: 0
                blocks-per-tick: -5
                reconnect-seconds: -1
                resume-minutes: -1
                """);

        assertEquals(new InstancesConfig("rpgroll_instances", 128, 1, 100, 0, 0, true), InstancesConfig.from(yaml));
    }
}
