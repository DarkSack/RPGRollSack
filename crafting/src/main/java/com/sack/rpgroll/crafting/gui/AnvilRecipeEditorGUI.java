package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.crafting.anvil.AnvilRecipeDefinition;
import com.sack.rpgroll.crafting.anvil.AnvilRecipeManager;
import com.sack.rpgroll.crafting.condition.RecipeCondition;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Edita una {@code AnvilRecipeDefinition} completa. */
public class AnvilRecipeEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "yunque_editor";
    static final int SIZE = 45;

    static final int BASE_SLOT = 11;
    static final int ADDITION_SLOT = 12;
    static final int RESULT_TYPE_SLOT = 14;
    static final int RESULT_VALUE_SLOT = 15;
    static final int RESULT_AMOUNT_SLOT = 16;
    static final int REPAIR_COST_SLOT = 21;
    static final int CONDITIONS_SLOT = 23;
    static final int DELETE_SLOT = 44;
    static final int BACK_SLOT = 40;

    private final AnvilRecipeManager recipeManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private AnvilRecipeDefinition current;

    public AnvilRecipeEditorGUI(Player player, AnvilRecipeDefinition recipe, AnvilRecipeManager recipeManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, CraftingMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.anvil_recipe.editor_title", "id",
                recipe.id()), NamedTextColor.GOLD)), SIZE);
        this.current = recipe;
        this.recipeManager = recipeManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(AnvilRecipeDefinition updated) {
        current = updated;
        recipeManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CraftingMenus.filler());
        }

        setItem(BASE_SLOT, CraftingMenus.button(new ItemBuilder(Material.ANVIL)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.anvil_recipe.field_base", "value", IngredientSpecFormat.format(current.baseIngredient())), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_retype"),
                                        NamedTextColor.GRAY)).build()));

        setItem(ADDITION_SLOT, CraftingMenus.button(new ItemBuilder(Material.NETHERITE_INGOT)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.anvil_recipe.field_addition", "value", IngredientSpecFormat.format(current.additionIngredient())), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_retype"),
                                        NamedTextColor.GRAY)).build()));

        setItem(RESULT_TYPE_SLOT, CraftingMenus.button(new ItemBuilder(Material.CHEST)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.result_type", "value", current.result().type()), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.toggle_material_item_hint"),
                                        NamedTextColor.GRAY)).build()));

        setItem(RESULT_VALUE_SLOT, CraftingMenus.button(new ItemBuilder(Material.PAPER)
                .setName(ComponentUtils.parseWithDefault(
                        chatPromptManager.lang().raw("gui.common.result_value", "value", current.result().value()),
                                NamedTextColor.YELLOW)).build()));

        setItem(RESULT_AMOUNT_SLOT, CraftingMenus.button(new ItemBuilder(Material.HOPPER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.result_amount", "value", current.result().amount()), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_inc_dec", "inc", "+1", "dec", "-1"),
                                        NamedTextColor.GRAY)).build()));

        setItem(REPAIR_COST_SLOT, CraftingMenus.button(new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.anvil_recipe.field_repair_cost", "value", current.repairCostLevels()), NamedTextColor.GREEN))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_inc_dec", "inc", "+1", "dec", "-1"),
                                        NamedTextColor.GRAY)).build()));

        setItem(CONDITIONS_SLOT, CraftingMenus.button(new ItemBuilder(Material.COMPARATOR)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.conditions_count", "count", current.conditions().size()), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_edit_list"),
                                        NamedTextColor.GRAY)).build()));

        setItem(DELETE_SLOT, CraftingMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(ComponentUtils.parseWithDefault(
                        chatPromptManager.lang().raw("gui.anvil_recipe.delete"), NamedTextColor.RED))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.shift_remove"),
                                        NamedTextColor.GRAY)).build()));

        setItem(BACK_SLOT,
                CraftingMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == BASE_SLOT) {
            promptIngredient(chatPromptManager.lang().raw("gui.anvil_recipe.label_base"), this::withBase);
        } else if (slot == ADDITION_SLOT) {
            promptIngredient(chatPromptManager.lang().raw("gui.anvil_recipe.label_addition"), this::withAddition);
        } else if (slot == RESULT_TYPE_SLOT) {
            replace(withResult(ResultFields.toggled(current.result())));
        } else if (slot == RESULT_VALUE_SLOT) {
            ResultFields.ask(chatPromptManager, player, "gui.common.prompt_result_value", current.result(),
                    result -> replace(withResult(result)));
        } else if (slot == RESULT_AMOUNT_SLOT) {
            replace(withResult(ResultFields.amount(current.result(), sign)));
        } else if (slot == REPAIR_COST_SLOT) {
            replace(withRepairCost(Math.max(0, current.repairCostLevels() + sign)));
        } else if (slot == CONDITIONS_SLOT) {
            new RecipeConditionsEditorGUI(player, chatPromptManager.lang().raw("gui.conditions.title", "id", current.id()), current.conditions(),
                    chatPromptManager, this::replaceConditions, this::open).open();
        } else if (slot == DELETE_SLOT && event.isShiftClick()) {
            recipeManager.delete(current.id());
            onBack.run();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptIngredient(String label, java.util.function.Function<IngredientSpec, AnvilRecipeDefinition> withFn) {
        chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.common.prompt_ingredient", "label", label),
                line -> ChatFormats.read(player, chatPromptManager.lang(), line, IngredientSpecFormat::parse,
                        spec -> replace(withFn.apply(spec))));
    }

    private void replaceConditions(List<RecipeCondition> updated) {
        replace(withConditions(updated));
    }

    private AnvilRecipeDefinition withBase(IngredientSpec v) {
        return rebuild(v, current.additionIngredient(), current.result(), current.repairCostLevels(),
                current.conditions());
    }

    private AnvilRecipeDefinition withAddition(IngredientSpec v) {
        return rebuild(current.baseIngredient(), v, current.result(), current.repairCostLevels(),
                current.conditions());
    }

    private AnvilRecipeDefinition withResult(RecipeResult v) {
        return rebuild(current.baseIngredient(), current.additionIngredient(), v, current.repairCostLevels(),
                current.conditions());
    }

    private AnvilRecipeDefinition withRepairCost(int v) {
        return rebuild(current.baseIngredient(), current.additionIngredient(), current.result(), v,
                current.conditions());
    }

    private AnvilRecipeDefinition withConditions(List<RecipeCondition> v) {
        return rebuild(current.baseIngredient(), current.additionIngredient(), current.result(),
                current.repairCostLevels(), v);
    }

    private AnvilRecipeDefinition rebuild(IngredientSpec base, IngredientSpec addition, RecipeResult result,
            int repairCostLevels, List<RecipeCondition> conditions) {
        return new AnvilRecipeDefinition(current.id(), base, addition, result, repairCostLevels, conditions);
    }

}
