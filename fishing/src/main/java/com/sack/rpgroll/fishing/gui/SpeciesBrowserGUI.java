package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fishing.core.BaitManager;
import com.sack.rpgroll.fishing.core.FishBehaviorType;
import com.sack.rpgroll.fishing.core.FishCategory;
import com.sack.rpgroll.fishing.core.FishRarity;
import com.sack.rpgroll.fishing.core.FishSpecies;
import com.sack.rpgroll.fishing.core.FishSpeciesManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SpeciesBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "especies";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final FishSpeciesManager speciesManager;
    private final BaitManager baitManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private List<FishSpecies> species = List.of();

    public SpeciesBrowserGUI(Player player, FishSpeciesManager speciesManager, BaitManager baitManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, FishingMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.species.browser_title")),
                SIZE);
        this.speciesManager = speciesManager;
        this.baitManager = baitManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        species = List.copyOf(speciesManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FishingMenus.filler());
        }

        for (int i = 0; i < species.size() && i < 36; i++) {

            FishSpecies fish = species.get(i);

            setItem(i, new ItemBuilder(parseMaterial(fish.icon()))
                    .setName(ComponentUtils.parseWithDefault((fish.legendary() ? "★ " : "") + fish.displayName(),
                            fish.legendary() ? NamedTextColor.GOLD : NamedTextColor.AQUA))
                    .setLore(lang.component("gui.common.id_label", "id", fish.id()),
                            Component.text(lang.name(fish.category()) + " · " + lang.name(fish.rarity()), NamedTextColor.GRAY),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, FishingMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.species.new_button"))
                .build()));

        setItem(BACK_SLOT, FishingMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < species.size() && slot < 36) {
            new SpeciesEditorGUI(player, species.get(slot), speciesManager, baitManager, chatPromptManager,
                    this::open).open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        chatPromptManager.prompt(player, lang.raw("gui.species.prompt_new_id"), value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (speciesManager.exists(id)) {
                        lang.send(player, "gui.species.already_exists");
                        return;
                    }

                    FishSpecies fish = new FishSpecies(id, id, "COD", 0, "", FishCategory.FRESHWATER, FishRarity.COMMON,
                            Set.of(), Set.of(), Set.of(), 0.5, 2.0, 10, 40, 5, 5, FishBehaviorType.SLOW, Set.of(),
                            Set.of(), Set.of(), Set.of(), false, 0, false, null, null, null);

                    speciesManager.save(fish);
                }));
    }

    static Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.COD;
        }
    }

}
