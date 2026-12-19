package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.traders.model.FactionDef;
import org.bukkit.configuration.file.YamlConfiguration;

/** Lee {@code factions/<id>.yml}. */
public final class FactionParser implements ContentParser<FactionDef> {

    @Override
    public FactionDef parse(YamlConfiguration c) {
        String id = TraderParser.requireId(c);
        String ascension = c.getString("ascension-faction", "").trim();
        return new FactionDef(id, c.getString("display-name", id), ascension.isEmpty() ? null : ascension);
    }
}
