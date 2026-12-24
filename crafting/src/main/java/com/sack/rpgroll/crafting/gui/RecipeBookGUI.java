package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.discovery.DiscoveryService;
import com.sack.rpgroll.crafting.recipe.CustomRecipe;
import com.sack.rpgroll.crafting.recipe.CustomRecipeManager;
import com.sack.rpgroll.crafting.station.CustomStationManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

/**
 * Libro de recetas del jugador: muestra todas las {@code CustomRecipe} que
 * ya descubrió con su ícono e ingredientes reales, y las que no con un
 * ítem "???" — recorrer las recetas nunca revela una todavía no descubierta.
 */
public class RecipeBookGUI extends InventoryGUI {

    static final String BACKGROUND = "recetario";

    static final int SIZE = 54;
    static final int PAGE = 45;
    static final int PREV_SLOT = 45;
    static final int NEXT_SLOT = 53;

    private final CustomRecipeManager recipeManager;
    private final CustomStationManager stationManager;
    private final DiscoveryService discoveryService;
    private final LangManager lang;
    private final List<CustomRecipe> recipes;
    private int page;

    public RecipeBookGUI(Player player, CustomRecipeManager recipeManager, CustomStationManager stationManager,
            DiscoveryService discoveryService, LangManager lang) {
        super(player, CraftingMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.title"), NamedTextColor.DARK_AQUA)), SIZE);
        this.recipeManager = recipeManager;
        this.stationManager = stationManager;
        this.discoveryService = discoveryService;
        this.lang = lang;
        this.recipes = List.copyOf(recipeManager.getAll());
    }

    @Override
    public void build() {

        clear();

        var discovery = discoveryService.get(player.getUniqueId());

        for (int slot = PAGE; slot < SIZE; slot++) {
            setItem(slot, CraftingMenus.filler());
        }
        if (page > 0) {
            setItem(PREV_SLOT, CraftingMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.common.prev_page")).build(), "previous"));
        }
        if (hasNext()) {
            setItem(NEXT_SLOT, CraftingMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.common.next_page")).build(), "next"));
        }

        for (int i = 0; i < PAGE && page * PAGE + i < recipes.size(); i++) {

            CustomRecipe recipe = recipes.get(page * PAGE + i);

            if (!discovery.hasDiscovered(recipe.id())) {
                setItem(i, new ItemBuilder(Material.BARRIER)
                        .setName(ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.undiscovered_name"), NamedTextColor.DARK_GRAY))
                        .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.undiscovered_lore"), NamedTextColor.GRAY))
                        .build());
                continue;
            }

            String stationName = stationManager.get(recipe.stationId())
                    .map(com.sack.rpgroll.crafting.station.CustomStation::displayName)
                    .orElse(recipe.stationId());

            setItem(i, new ItemBuilder(parseMaterial(recipe.icon()))
                    .setName(ComponentUtils.parse(recipe.displayName()))
                    .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.station_lore", "value", stationName), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.result_lore", "value", recipe.result().value(),
                                    "amount", recipe.result().amount()), NamedTextColor.YELLOW),
                            ComponentUtils.parseWithDefault(lang.raw("gui.recipe_book.ingredients_lore", "count", recipe.ingredients().size()), NamedTextColor.GRAY))
                    .build());
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getSlot() == PREV_SLOT && page > 0) {
            page--;
            build();
        } else if (event.getSlot() == NEXT_SLOT && hasNext()) {
            page++;
            build();
        }
    }

    private boolean hasNext() {
        return (page + 1) * PAGE < recipes.size();
    }

    private Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.BOOK;
        }
    }

}
