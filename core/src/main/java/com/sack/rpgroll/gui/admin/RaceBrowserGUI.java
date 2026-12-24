package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.api.race.Race;
import com.sack.rpgroll.api.race.RacePhysicalModifiers;
import com.sack.rpgroll.race.RaceManagerImpl;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public class RaceBrowserGUI extends ContentBrowser<Race> {

    static final String BACKGROUND = "razas_admin";

    private final RaceManagerImpl raceManager;

    public RaceBrowserGUI(Player player, RaceManagerImpl raceManager, ChatPromptManager chatPromptManager) {
        super(player, BACKGROUND, "race_browser_gui", chatPromptManager, raceManager::getAll);
        this.raceManager = raceManager;
    }

    @Override
    Material icon() {
        return Material.PLAYER_HEAD;
    }

    @Override
    Component summary(Race race) {
        return lang.component("race_browser_gui.attribute_count", "count", race.baseAttributes().size());
    }

    @Override
    void edit(Race race) {
        new RaceEditorGUI(player, race, raceManager, chatPromptManager, lang, this::open).open();
    }

    @Override
    void create(String id) {
        raceManager.save(new Race(id, id, "", Map.of(), List.of(), "", List.of(), RacePhysicalModifiers.none()));
    }

}
