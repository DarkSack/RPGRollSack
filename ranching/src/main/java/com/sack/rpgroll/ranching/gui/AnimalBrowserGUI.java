package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.ranching.core.animal.Animal;
import com.sack.rpgroll.ranching.core.animal.AnimalManager;
import com.sack.rpgroll.ranching.core.breeds.BreedManager;
import com.sack.rpgroll.ranching.core.species.Species;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

/** Lista todos los animales rastreados, paginada — click en uno abre su ficha completa (genética, linaje, salud). */
public class AnimalBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "animales";
    static final int SIZE = 45;
    static final int PER_PAGE = 36;
    static final int PREV_SLOT = 38;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final AnimalManager animalManager;
    private final SpeciesManager speciesManager;
    private final BreedManager breedManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<Animal> animals = List.of();
    private int page;

    public AnimalBrowserGUI(Player player, AnimalManager animalManager, SpeciesManager speciesManager,
            BreedManager breedManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, RanchMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.hub.animals"), NamedTextColor.GOLD)),
                SIZE);
        this.animalManager = animalManager;
        this.speciesManager = speciesManager;
        this.breedManager = breedManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        animals = List.copyOf(animalManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, RanchMenus.filler());
        }

        int totalPages = Math.max(1, (animals.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, totalPages - 1));
        int start = page * PER_PAGE;

        for (int i = 0; i < PER_PAGE && start + i < animals.size(); i++) {

            Animal animal = animals.get(start + i);
            Species species = speciesManager.get(animal.speciesId()).orElse(null);

            setItem(i, new ItemBuilder(species != null
                    ? SpeciesBrowserGUI.parseMaterial(species.icon(), Material.COW_SPAWN_EGG)
                    : Material.BARRIER)
                    .setName(name(species, animal))
                    .setLore(
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.sex", "sex", animal.sex()), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.stage", "stage", animal.stage()), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.quality", "quality", animal.quality()), NamedTextColor.GOLD),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.generation", "gen", animal.generation()), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.health_happiness", "health",
                                    String.format(Locale.ROOT, "%.0f", animal.health()), "happiness",
                                    String.format(Locale.ROOT, "%.0f", animal.happiness())), NamedTextColor.GREEN),
                            animal.isSick()
                                    ? ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.sick", "disease", animal.activeDiseaseId()), NamedTextColor.RED)
                                    : ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.healthy"), NamedTextColor.GREEN),
                            animal.isPregnant() ? ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.animal.pregnant"), NamedTextColor.LIGHT_PURPLE)
                                    : Component.text(""))
                    .build());
        }

        if (page > 0) {
            setItem(PREV_SLOT, RanchMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.prev_page"),
                    NamedTextColor.GRAY)).build(), "previous"));
        }

        if (page < totalPages - 1) {
            setItem(NEXT_SLOT, RanchMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.next_page"),
                    NamedTextColor.GRAY)).build(), "next"));
        }

        setItem(BACK_SLOT,
                RanchMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int index = page * PER_PAGE + slot;

        if (slot < PER_PAGE && index < animals.size()) {
            new AnimalDetailGUI(player, animals.get(index), speciesManager, breedManager, chatPromptManager,
                    this::open).open();
        } else if (slot == PREV_SLOT) {
            page--;
            build();
        } else if (slot == NEXT_SLOT) {
            page++;
            build();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    /** «Vaca #1a2b3c4d». Con el nombre tal cual salían a la vista sus códigos de color. */
    static Component name(Species species, Animal animal) {
        return ComponentUtils.parseWithDefault((species != null ? species.displayName() : animal.speciesId())
                + " &8#" + animal.id().toString().substring(0, 8), NamedTextColor.YELLOW);
    }

}
