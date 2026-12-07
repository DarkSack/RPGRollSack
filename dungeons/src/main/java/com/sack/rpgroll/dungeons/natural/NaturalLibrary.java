package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

/** Carga las ruinas naturales de {@code plugins/RPGRoll-Dungeons/naturals/*.yml}. */
public class NaturalLibrary extends ContentManager<NaturalDefinition> {

    public NaturalLibrary(JavaPlugin dungeonsPlugin) {
        super(JavaPlugin.getProvidingPlugin(NaturalLibrary.class), new YamlLoader(dungeonsPlugin), "naturals",
                "ruina natural", new NaturalParser());
    }

    /** Un servidor sin ruinas naturales funciona igual: vacío se informa, no se avisa. */
    @Override
    protected boolean optionalContent() {
        return true;
    }
}
