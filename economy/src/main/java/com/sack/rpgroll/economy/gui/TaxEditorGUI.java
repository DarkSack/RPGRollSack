package com.sack.rpgroll.economy.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.economy.tax.TaxRule;
import com.sack.rpgroll.economy.tax.TaxRuleManager;
import com.sack.rpgroll.economy.tax.TaxType;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

public class TaxEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "impuesto";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int TYPE_SLOT = 11;
    static final int RATE_SLOT = 12;
    static final int APPLIES_TO_SLOT = 13;
    static final int ENABLED_SLOT = 14;
    static final int DELETE_SLOT = 31;
    static final int BACK_SLOT = 40;

    private final TaxRuleManager taxRuleManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private final LangManager lang;
    private TaxRule current;

    public TaxEditorGUI(Player player, TaxRule rule, TaxRuleManager taxRuleManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, EconomyMenus.title(BACKGROUND, ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("tax.editor.title", "id", rule.id()), NamedTextColor.GOLD)), SIZE);
        this.current = rule;
        this.taxRuleManager = taxRuleManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
        this.lang = chatPromptManager.lang();
    }

    private void replace(TaxRule updated) {
        current = updated;
        taxRuleManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EconomyMenus.filler());
        }

        setItem(NAME_SLOT, EconomyMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("common.label_name", "value", current.displayName())).build()));

        setItem(TYPE_SLOT, EconomyMenus.button(new ItemBuilder(Material.COMPARATOR)
                .setName(lang.component("tax.editor.type", "value", current.type()))
                .setLore(lang.component("tax.editor.click_rotate")).build()));

        setItem(RATE_SLOT, EconomyMenus.button(new ItemBuilder(Material.GOLD_NUGGET)
                .setName(lang.component("tax.editor.rate", "value", current.ratePercent()))
                .setLore(lang.component("tax.editor.click_rate")).build()));

        setItem(APPLIES_TO_SLOT, EconomyMenus.button(new ItemBuilder(Material.HOPPER)
                .setName(lang.component("tax.editor.applies_to", "value", current.appliesTo().isEmpty()
                        ? lang.raw("common.all") : String.join(", ", current.appliesTo())))
                .setLore(lang.component("tax.editor.applies_hint1"), lang.component("tax.editor.applies_hint2"),
                        lang.component("common.clear_hint"))
                .build()));

        setItem(ENABLED_SLOT, EconomyMenus.toggle(new ItemBuilder(current.enabled() ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE)
                .setName(lang.component("tax.editor.enabled", "value", current.enabled()))
                .setLore(lang.component("common.click_toggle")).build(), current.enabled()));

        setItem(DELETE_SLOT, EconomyMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(lang.component("tax.editor.delete")).build()));

        setItem(BACK_SLOT, EconomyMenus.button(ItemBuilder.createCancelButton(lang.raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        double sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("common.prompt_new_name"), line -> ChatFormats.read(player, lang,
                    line, ChatFormats::text, value -> replace(new TaxRule(current.id(), value, current.type(),
                            current.ratePercent(), current.appliesTo(), current.enabled()))));
        } else if (slot == TYPE_SLOT) {
            TaxType[] values = TaxType.values();
            TaxType next = values[(current.type().ordinal() + 1) % values.length];
            replace(new TaxRule(current.id(), current.displayName(), next, current.ratePercent(), current.appliesTo(),
                    current.enabled()));
        } else if (slot == RATE_SLOT) {
            replace(new TaxRule(current.id(), current.displayName(), current.type(),
                    Math.max(0, Math.min(100, current.ratePercent() + sign)), current.appliesTo(), current.enabled()));
        } else if (slot == APPLIES_TO_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "tax.editor.prompt_applies_to",
                    value -> replace(new TaxRule(current.id(), current.displayName(), current.type(),
                            current.ratePercent(), ChatFormats.list(value), current.enabled())));
        } else if (slot == ENABLED_SLOT) {
            replace(new TaxRule(current.id(), current.displayName(), current.type(), current.ratePercent(),
                    current.appliesTo(), !current.enabled()));
        } else if (slot == DELETE_SLOT) {
            taxRuleManager.delete(current.id());
            onBack.run();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
