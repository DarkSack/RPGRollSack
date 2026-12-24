package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.genetics.Gene;
import com.sack.rpgroll.ranching.core.genetics.GeneDominance;
import com.sack.rpgroll.ranching.core.genetics.GeneManager;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

public class GeneBrowserGUI extends ContentBrowser<Gene> {

    static final String BACKGROUND = "genes_admin";

    private final GeneManager geneManager;
    private final SpeciesManager speciesManager;

    public GeneBrowserGUI(Player player, GeneManager geneManager, SpeciesManager speciesManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gene", "genes", chatPromptManager, geneManager::getAll, onBack);
        this.geneManager = geneManager;
        this.speciesManager = speciesManager;
    }

    @Override
    String name(Gene gene) {
        return gene.displayName();
    }

    @Override
    Material icon(Gene gene) {
        return Material.NETHER_STAR;
    }

    @Override
    List<String> summary(Gene gene) {
        return List.of(lang.raw("gui.gene.browser.attribute_key_line", "key", gene.attributeKey()),
                lang.raw("gui.gene.browser.dominance_line", "dominance", gene.dominance()));
    }

    @Override
    void edit(Gene gene) {
        new GeneEditorGUI(player, gene, geneManager, speciesManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        geneManager.save(new Gene(id, id, "", id, GeneDominance.MIXED, 0, 100, Set.of(), List.of()));
    }
}
