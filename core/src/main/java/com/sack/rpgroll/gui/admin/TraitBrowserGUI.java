package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gameplay.trait.Trait;
import com.sack.rpgroll.gameplay.trait.TraitEffect;
import com.sack.rpgroll.gameplay.trait.TraitManager;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;


public class TraitBrowserGUI extends ContentBrowser<Trait> {

    static final String BACKGROUND = "rasgos_admin";

    private final TraitManager traitManager;

    public TraitBrowserGUI(Player player, TraitManager traitManager, ChatPromptManager chatPromptManager) {
        super(player, BACKGROUND, "trait_browser_gui", chatPromptManager, traitManager::getAll);
        this.traitManager = traitManager;
    }

    @Override
    Material icon() {
        return Material.NETHER_STAR;
    }

    @Override
    Component summary(Trait trait) {
        return lang.component("trait_browser_gui.level", "level", trait.requiredLevel());
    }

    @Override
    void edit(Trait trait) {
        new TraitEditorGUI(player, trait, traitManager, chatPromptManager, lang, this::open).open();
    }

    @Override
    void create(String id) {
        traitManager.save(new Trait(id, id, "", 1, TraitEffect.empty()));
    }

}
