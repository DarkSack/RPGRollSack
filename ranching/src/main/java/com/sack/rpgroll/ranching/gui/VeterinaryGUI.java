package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.ranching.core.animal.Animal;
import com.sack.rpgroll.ranching.core.animal.AnimalManager;
import com.sack.rpgroll.ranching.core.health.Disease;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;
import com.sack.rpgroll.ranching.core.species.Species;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Panel administrativo: lista solo los animales enfermos y permite curarlos de un click. */
public class VeterinaryGUI extends InventoryGUI {

    static final String BACKGROUND = "veterinaria";
    static final int SIZE = 45;
    static final int PER_PAGE = 36;
    static final int PREV_SLOT = 38;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final AnimalManager animalManager;
    private final DiseaseManager diseaseManager;
    private final SpeciesManager speciesManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<Animal> sickAnimals = List.of();
    private int page;

    public VeterinaryGUI(Player player, AnimalManager animalManager, DiseaseManager diseaseManager,
            SpeciesManager speciesManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, RanchMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.hub.veterinary"),
                NamedTextColor.RED)), SIZE);
        this.animalManager = animalManager;
        this.diseaseManager = diseaseManager;
        this.speciesManager = speciesManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        sickAnimals = animalManager.getAll().stream().filter(Animal::isSick).toList();
        page = Math.min(page, Math.max(0, sickAnimals.size() - 1) / PER_PAGE);
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, RanchMenus.filler());
        }

        if (sickAnimals.isEmpty()) {
            setItem(22, new ItemBuilder(Material.LIME_DYE)
                    .setName(ComponentUtils.parseWithDefault(
                            chatPromptManager.lang().raw("gui.veterinary.none_sick"), NamedTextColor.GREEN)).build());
        }

        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < sickAnimals.size(); i++) {

            Animal animal = sickAnimals.get(page * PER_PAGE + i);
            Disease disease = diseaseManager.get(animal.activeDiseaseId()).orElse(null);
            Species species = speciesManager.get(animal.speciesId()).orElse(null);

            setItem(i, new ItemBuilder(Material.ROTTEN_FLESH)
                    .setName(AnimalBrowserGUI.name(species, animal))
                    .setLore(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.veterinary.disease", "disease",
                                    disease != null ? disease.displayName() : animal.activeDiseaseId()), NamedTextColor.RED),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.veterinary.ticks_remaining", "ticks",
                                    animal.diseaseRemainingTicks()), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.veterinary.click_to_cure"), NamedTextColor.GREEN))
                    .build());
        }

        var lang = chatPromptManager.lang();
        if (page > 0) {
            setItem(PREV_SLOT, RanchMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.common.prev_page")).build(), "previous"));
        }
        if (hasNext()) {
            setItem(NEXT_SLOT, RanchMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.common.next_page")).build(), "next"));
        }

        setItem(BACK_SLOT,
                RanchMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        int index = page * PER_PAGE + slot;
        if (slot < PER_PAGE && index < sickAnimals.size()) {

            Animal animal = sickAnimals.get(index);
            animal.cure();
            animalManager.save(animal);
            player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.veterinary.cured"), NamedTextColor.GREEN));
            build();
            return;
        }

        if (slot == PREV_SLOT && page > 0) {
            page--;
            build();
            return;
        }
        if (slot == NEXT_SLOT && hasNext()) {
            page++;
            build();
            return;
        }
        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private boolean hasNext() {
        return (page + 1) * PER_PAGE < sickAnimals.size();
    }

}
