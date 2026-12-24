package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.api.playerclass.PlayerClass;
import com.sack.rpgroll.playerclass.ClassManagerImpl;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public class ClassBrowserGUI extends ContentBrowser<PlayerClass> {

    static final String BACKGROUND = "clases_admin";

    private final ClassManagerImpl classManager;

    public ClassBrowserGUI(Player player, ClassManagerImpl classManager, ChatPromptManager chatPromptManager) {
        super(player, BACKGROUND, "class_browser_gui", chatPromptManager, classManager::getAll);
        this.classManager = classManager;
    }

    @Override
    Material icon() {
        return Material.IRON_SWORD;
    }

    @Override
    Component summary(PlayerClass playerClass) {
        return lang.component("class_browser_gui.attribute_count", "count", playerClass.baseAttributes().size());
    }

    @Override
    void edit(PlayerClass playerClass) {
        new ClassEditorGUI(player, playerClass, classManager, chatPromptManager, lang, this::open).open();
    }

    @Override
    void create(String id) {
        classManager.save(new PlayerClass(id, id, "", Map.of(), List.of(), "", List.of()));
    }

}
