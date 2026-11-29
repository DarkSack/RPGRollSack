package com.sack.rpgroll.traps.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapDefinition;

import java.util.List;

/** Nombre y lore de una trampa: la clave de lang si existe, y si no, lo que dice el YAML. */
public final class TrapTexts {

    private TrapTexts() {
    }

    public static String name(LangManager lang, TrapDefinition def) {
        String key = "trap." + def.id() + ".name";
        String text = lang.raw(key);
        // LangManager devuelve la clave misma cuando no existe.
        return key.equals(text) ? def.displayName() : text;
    }

    public static List<String> lore(LangManager lang, TrapDefinition def) {
        String key = "trap." + def.id() + ".lore";
        String text = lang.raw(key);

        if (key.equals(text)) {
            return def.description().isBlank() ? List.of() : List.of(def.description());
        }

        return List.of(text.split("\n"));
    }
}
