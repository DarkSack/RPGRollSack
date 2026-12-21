package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.List;

/** Cómo se llaman: lang {@code overhaul.elite.<id>.name} o, si no está, el nombre del archivo. */
public final class EliteNames {

    private static final Component DOT = Component.text(" ·", NamedTextColor.DARK_GRAY);

    private final LangManager lang;

    public EliteNames(LangManager lang) {
        this.lang = lang;
    }

    public String name(EliteDefinition elite) {
        String key = "overhaul.elite." + elite.id() + ".name";
        String translated = lang.raw(key);
        return translated.equals(key) ? elite.name() : translated;
    }

    /** Lo que va delante del nombre en la barra de vida: «Rareza · Modificador ·»; sin modificadores, la rareza tal cual. */
    public Component prefix(Component rarity, List<EliteDefinition> elites) {
        if (elites.isEmpty()) {
            return rarity;
        }
        TextComponent.Builder prefix = Component.text();
        if (rarity != null) {
            prefix.append(rarity).append(DOT).append(Component.space());
        }
        for (int i = 0; i < elites.size(); i++) {
            if (i > 0) {
                prefix.append(Component.space());
            }
            prefix.append(ComponentUtils.parse(name(elites.get(i)))).append(DOT);
        }
        return prefix.build();
    }

}
