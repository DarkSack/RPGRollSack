package com.sack.rpgroll.utilities;

import com.sack.rpgroll.common.lang.LangManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Los textos de la base y, para las claves que no tiene, los de las expansiones. */
final class UtilitiesLang extends LangManager {
    private final Expansions expansions;

    UtilitiesLang(Plugin plugin, Expansions expansions) {
        super(plugin, List.of("es", "en", "pt_BR"), "es");
        this.expansions = expansions;
    }

    @Override
    public String raw(String key, Object... placeholderPairs) {
        String own = super.raw(key, placeholderPairs);
        return own.equals(key) ? expansions.raw(key, placeholderPairs) : own;
    }

    @Override
    public Component component(String key, Object... placeholderPairs) {
        // El juego pone en cursiva los nombres y la lore de los ítems si no se dice lo contrario.
        return super.component(key, placeholderPairs)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
