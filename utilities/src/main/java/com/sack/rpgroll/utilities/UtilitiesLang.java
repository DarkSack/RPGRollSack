package com.sack.rpgroll.utilities;

import com.sack.rpgroll.common.lang.LangManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Los nombres de blocks/; luego los textos de la base y, para las claves que no tiene, los de las expansiones. */
final class UtilitiesLang extends LangManager {
    private static final List<String> LOCALES = List.of("es", "en", "pt_BR");
    private final Expansions expansions;

    UtilitiesLang(Plugin plugin, Expansions expansions) {
        super(plugin, LOCALES, "es");
        this.expansions = expansions;
    }

    /** El idioma de config.yml si se admite; si no, es (los nombres de blocks/ solo se buscan en el idioma que se pase). */
    static String supported(String language) {
        return language != null && LOCALES.contains(language) ? language : "es";
    }

    @Override
    public String raw(String key, Object... placeholderPairs) {
        // El name de blocks/ manda: un lang/ editado de antes de los dispositivos en YAML trae los nombres viejos.
        String block = expansions.blockName(key);
        if (block != null) return block;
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
