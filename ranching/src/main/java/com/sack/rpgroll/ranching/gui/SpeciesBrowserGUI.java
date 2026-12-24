package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.species.Species;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SpeciesBrowserGUI extends ContentBrowser<Species> {

    static final String BACKGROUND = "especies_admin";

    private final SpeciesManager speciesManager;

    public SpeciesBrowserGUI(Player player, SpeciesManager speciesManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, BACKGROUND, "species", "species", chatPromptManager, speciesManager::getAll, onBack);
        this.speciesManager = speciesManager;
    }

    @Override
    String name(Species species) {
        return species.displayName();
    }

    @Override
    Material icon(Species species) {
        return parseMaterial(species.icon(), Material.COW_SPAWN_EGG);
    }

    @Override
    List<String> summary(Species species) {
        return List.of(lang.raw("gui.species.browser.entity_line", "entity", species.entityType()));
    }

    @Override
    void edit(Species species) {
        new SpeciesEditorGUI(player, species, speciesManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        speciesManager.save(new Species(id, id, "COW_SPAWN_EGG", "", "COW", Set.of(), Map.of(), 100, 300, 6000, 12000,
                240000, 24000, 1, 1, 0.5, Set.of()));
    }

    static Material parseMaterial(String raw, Material fallback) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
