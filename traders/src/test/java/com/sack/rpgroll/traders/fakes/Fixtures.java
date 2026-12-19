package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.registry.FactionParser;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TradeParser;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Files;
import java.nio.file.Path;

/** El contenido de fábrica, leído de src/main/resources. */
public final class Fixtures {

    private Fixtures() {
    }

    private static YamlConfiguration yaml(String file) {
        try {
            YamlConfiguration c = new YamlConfiguration();
            c.loadFromString(Files.readString(Path.of("src/main/resources/" + file)));
            return c;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static TraderDef trader(String id) {
        return new TraderParser().parse(yaml("traders/" + id + ".yml"));
    }

    public static TradeDef trade(String id) {
        return new TradeParser().parse(yaml("trades/" + id + ".yml"));
    }

    public static FactionDef faction(String id) {
        return new FactionParser().parse(yaml("factions/" + id + ".yml"));
    }
}
