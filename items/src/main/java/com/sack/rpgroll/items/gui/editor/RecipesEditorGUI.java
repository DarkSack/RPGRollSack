package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemRecipeDef;
import com.sack.rpgroll.items.core.RecipeType;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Map;

/**
 * Editor de recetas. SHAPELESS/FURNACE/STONECUTTER se agregan en una
 * línea; SHAPED pide la forma y el mapeo de letras en dos pasos (no entra
 * cómodo en una sola línea de chat).
 */
public class RecipesEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "recetas";
    public static final int SIZE = 45;
    public static final int ADD_SHAPELESS_SLOT = 38;
    public static final int ADD_SHAPED_SLOT = 39;
    public static final int ADD_FURNACE_SLOT = 40;
    public static final int ADD_STONECUTTER_SLOT = 41;
    public static final int BACK_SLOT = 44;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public RecipesEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.recipes.title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        for (int slot = 36; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        for (int i = 0; i < session.recipes.size() && i < 36; i++) {

            ItemRecipeDef recipe = session.recipes.get(i);

            setItem(i, new ItemBuilder(Material.CRAFTING_TABLE)
                    .setName(Component.text(recipe.type().name(), NamedTextColor.YELLOW))
                    .setLore(Component.text(recipeSummary(recipe), NamedTextColor.GRAY),
                            lang.component("editor.common.shift_click_remove"))
                    .build());
        }

        setItem(ADD_SHAPELESS_SLOT, ItemMenus.button(new ItemBuilder(Material.CRAFTING_TABLE)
                .setName(lang.component("editor.recipes.add_shapeless")).build()));
        setItem(ADD_SHAPED_SLOT, ItemMenus.button(new ItemBuilder(Material.CRAFTING_TABLE)
                .setName(lang.component("editor.recipes.add_shaped")).build()));
        setItem(ADD_FURNACE_SLOT, ItemMenus.button(new ItemBuilder(Material.FURNACE)
                .setName(lang.component("editor.recipes.add_furnace")).build()));
        setItem(ADD_STONECUTTER_SLOT, ItemMenus.button(new ItemBuilder(Material.STONECUTTER)
                .setName(lang.component("editor.recipes.add_stonecutter")).build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    private String recipeSummary(ItemRecipeDef recipe) {

        return switch (recipe.type()) {
            case SHAPED -> String.join("|", recipe.shape());
            case SHAPELESS -> String.join(",", recipe.ingredients());
            case FURNACE, STONECUTTER -> recipe.ingredients().isEmpty() ? "?" : recipe.ingredients().get(0);
            default -> recipe.sourceId() == null ? lang.raw("editor.recipes.no_data") : recipe.sourceId();
        };
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < session.recipes.size() && slot < 36) {
            if (event.isShiftClick()) {
                session.recipes.remove(slot);
                build();
            }
            return;
        }

        switch (slot) {
            case ADD_SHAPELESS_SLOT -> promptShapeless();
            case ADD_SHAPED_SLOT -> promptShaped();
            case ADD_FURNACE_SLOT -> promptSimple(RecipeType.FURNACE);
            case ADD_STONECUTTER_SLOT -> promptSimple(RecipeType.STONECUTTER);
            case BACK_SLOT -> onBack.run();
            default -> {
            }
        }
    }

    private void promptShapeless() {
        session.chatPromptManager.prompt(player, lang.raw("editor.recipes.prompt_shapeless"),
                value -> ChatFormats.read(player, lang, value, line -> ChatFormats.ingredients(line, this::isItem),
                        ingredients -> session.recipes.add(new ItemRecipeDef(RecipeType.SHAPELESS, List.of(),
                                Map.of(), ingredients, null, 200, null))));
    }

    private void promptShaped() {
        session.chatPromptManager.prompt(player, lang.raw("editor.recipes.prompt_shaped_rows"),
                rows -> ChatFormats.read(player, lang, rows, ChatFormats::shape,
                        shape -> session.chatPromptManager.prompt(player,
                                lang.raw("editor.recipes.prompt_shaped_key"),
                                value -> ChatFormats.read(player, lang, value,
                                        line -> ChatFormats.shapeKey(line, shape, this::isItem),
                                        key -> session.recipes.add(new ItemRecipeDef(RecipeType.SHAPED, shape, key,
                                                List.of(), null, 200, null))))));
    }

    private void promptSimple(RecipeType type) {
        session.chatPromptManager.prompt(player, lang.raw("editor.recipes.prompt_simple"),
                value -> ChatFormats.read(player, lang, value, line -> ChatFormats.ingredient(line, this::isItem),
                        input -> session.recipes.add(new ItemRecipeDef(type, List.of(), Map.of(), List.of(input),
                                null, 200, null))));
    }

    private boolean isItem(String id) {
        return session.itemManager.exists(id);
    }
}
