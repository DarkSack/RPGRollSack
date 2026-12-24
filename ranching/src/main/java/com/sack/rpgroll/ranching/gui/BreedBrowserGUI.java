package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.common.reskin.EntityReskin;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.breeds.Breed;
import com.sack.rpgroll.ranching.core.breeds.BreedManager;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class BreedBrowserGUI extends ContentBrowser<Breed> {

    static final String BACKGROUND = "razas_admin";

    private final BreedManager breedManager;
    private final SpeciesManager speciesManager;

    public BreedBrowserGUI(Player player, BreedManager breedManager, SpeciesManager speciesManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "breed", "breeds", chatPromptManager, breedManager::getAll, onBack);
        this.breedManager = breedManager;
        this.speciesManager = speciesManager;
    }

    @Override
    String name(Breed breed) {
        return breed.displayName();
    }

    @Override
    Material icon(Breed breed) {
        return Material.NAME_TAG;
    }

    @Override
    List<String> summary(Breed breed) {
        return List.of(lang.raw("gui.breed.browser.species_line", "species", breed.speciesId()));
    }

    @Override
    void edit(Breed breed) {
        new BreedEditorGUI(player, breed, breedManager, speciesManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        if (speciesManager.getAll().isEmpty()) {
            tell("gui.breed.browser.need_species_first");
            return;
        }
        breedManager.save(new Breed(id, id, "", speciesManager.getAll().iterator().next().id(), 1.0, 1.0, 1.0, 1.0,
                "Neutral", EntityReskin.NONE));
    }
}
