package com.sack.rpgroll.traders.integration;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Con qué plugins se conecta Traders: los que están en el servidor y no se apagaron en integrations.yml. */
public final class Integrations {

    private final Set<String> off = new HashSet<>();
    private final Predicate<String> pluginEnabled;

    public Integrations(ConfigurationSection yaml, Predicate<String> pluginEnabled, Consumer<String> warn) {
        this.pluginEnabled = pluginEnabled;
        for (String plugin : yaml.getKeys(false)) {
            if (!yaml.isBoolean(plugin)) {
                warn.accept("integrations.yml: " + plugin + " tiene que ser true o false: se queda en true.");
            } else if (!yaml.getBoolean(plugin)) {
                off.add(plugin);
            }
        }
    }

    public boolean on(String plugin) {
        return !off.contains(plugin) && pluginEnabled.test(plugin);
    }
}
