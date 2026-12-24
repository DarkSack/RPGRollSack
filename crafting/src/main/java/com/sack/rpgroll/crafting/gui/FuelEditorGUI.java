package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.crafting.fuel.FuelDefinition;
import com.sack.rpgroll.crafting.fuel.FuelManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

public class FuelEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "combustible_editor";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int ICON_SLOT = 11;
    static final int MATERIAL_OR_ITEM_SLOT = 12;
    static final int IS_CUSTOM_ITEM_SLOT = 13;
    static final int BURN_TICKS_SLOT = 15;
    static final int CONSUME_AMOUNT_SLOT = 16;
    static final int DELETE_SLOT = 44;
    static final int BACK_SLOT = 40;

    private final FuelManager fuelManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private FuelDefinition current;

    public FuelEditorGUI(Player player, FuelDefinition fuel, FuelManager fuelManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, CraftingMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.fuel.editor_title", "id", fuel.id()),
                NamedTextColor.GOLD)), SIZE);
        this.current = fuel;
        this.fuelManager = fuelManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(FuelDefinition updated) {
        current = updated;
        fuelManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CraftingMenus.filler());
        }

        setItem(NAME_SLOT, CraftingMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(chatPromptManager.lang().component("gui.common.field_name", "value",
                        current.displayName())).build()));

        setItem(ICON_SLOT, new ItemBuilder(FuelBrowserGUI.parseMaterial(current.icon()))
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.common.field_icon", "value", current.icon()), NamedTextColor.YELLOW)).build());

        setItem(MATERIAL_OR_ITEM_SLOT, CraftingMenus.button(new ItemBuilder(Material.PAPER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.fuel.field_material_or_item", "value", current.materialOrItemId()), NamedTextColor.AQUA))
                .build()));

        setItem(IS_CUSTOM_ITEM_SLOT, CraftingMenus.lamp(new ItemBuilder(current.isCustomItem()
                ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.fuel.field_is_custom_item", "value", current.isCustomItem()), NamedTextColor.GOLD))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_toggle"),
                                        NamedTextColor.GRAY)).build(), current.isCustomItem()));

        setItem(BURN_TICKS_SLOT, CraftingMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.fuel.field_burn_ticks", "value", current.burnTicks()), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_inc_dec", "inc", "+20", "dec", "-20"),
                                        NamedTextColor.GRAY)).build()));

        setItem(CONSUME_AMOUNT_SLOT, CraftingMenus.button(new ItemBuilder(Material.HOPPER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.fuel.field_consume_amount", "value", current.consumeAmount()), NamedTextColor.AQUA))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.click_inc_dec", "inc", "+1", "dec", "-1"),
                                        NamedTextColor.GRAY)).build()));

        setItem(DELETE_SLOT, CraftingMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(ComponentUtils.parseWithDefault(
                        chatPromptManager.lang().raw("gui.fuel.delete"), NamedTextColor.RED))
                .setLore(
                        ComponentUtils.parseWithDefault(
                                chatPromptManager.lang().raw("gui.common.shift_remove"),
                                        NamedTextColor.GRAY)).build()));

        setItem(BACK_SLOT,
                CraftingMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    /** Un material, o el id de un ítem propio si el combustible es de esos. */
    private String fuelItem(String line) {
        return current.isCustomItem() ? ChatFormats.text(line) : ChatFormats.material(line, Material::isItem);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.common.prompt_name", ChatFormats::text, value ->
                    replace(new FuelDefinition(current.id(), value, current.icon(), current.materialOrItemId(),
                    current.isCustomItem(), current.burnTicks(), current.consumeAmount())));
        } else if (slot == ICON_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.common.prompt_icon", line -> ChatFormats.material(line,
                    Material::isItem), value -> replace(new FuelDefinition(current.id(), current.displayName(), value,
                    current.materialOrItemId(), current.isCustomItem(), current.burnTicks(), current.consumeAmount())));
        } else if (slot == MATERIAL_OR_ITEM_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.fuel.prompt_material_or_item", this::fuelItem, value ->
                    replace(new FuelDefinition(current.id(), current.displayName(), current.icon(), value,
                    current.isCustomItem(), current.burnTicks(), current.consumeAmount())));
        } else if (slot == IS_CUSTOM_ITEM_SLOT) {
            replace(new FuelDefinition(current.id(), current.displayName(), current.icon(),
                    current.materialOrItemId(), !current.isCustomItem(), current.burnTicks(), current.consumeAmount()));
        } else if (slot == BURN_TICKS_SLOT) {
            replace(new FuelDefinition(current.id(), current.displayName(), current.icon(),
                    current.materialOrItemId(), current.isCustomItem(), Math.max(1, current.burnTicks() + sign * 20),
                    current.consumeAmount()));
        } else if (slot == CONSUME_AMOUNT_SLOT) {
            replace(new FuelDefinition(current.id(), current.displayName(), current.icon(),
                    current.materialOrItemId(), current.isCustomItem(), current.burnTicks(),
                    Math.max(1, current.consumeAmount() + sign)));
        } else if (slot == DELETE_SLOT && event.isShiftClick()) {
            fuelManager.delete(current.id());
            onBack.run();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
