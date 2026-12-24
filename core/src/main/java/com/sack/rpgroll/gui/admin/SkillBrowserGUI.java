package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gameplay.skill.Skill;
import com.sack.rpgroll.gameplay.skill.SkillManager;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;


public class SkillBrowserGUI extends ContentBrowser<Skill> {

    static final String BACKGROUND = "habilidades_admin";

    private final SkillManager skillManager;

    public SkillBrowserGUI(Player player, SkillManager skillManager, ChatPromptManager chatPromptManager) {
        super(player, BACKGROUND, "skill_browser_gui", chatPromptManager, skillManager::getAll);
        this.skillManager = skillManager;
    }

    @Override
    Material icon() {
        return Material.BLAZE_POWDER;
    }

    @Override
    Component summary(Skill skill) {
        return lang.component("skill_browser_gui.level", "level", skill.requiredLevel());
    }

    @Override
    void edit(Skill skill) {
        new SkillEditorGUI(player, skill, skillManager, chatPromptManager, lang, this::open).open();
    }

    @Override
    void create(String id) {
        skillManager.save(new Skill(id, id, "", 1, 0, 0, 1.0));
    }

}
