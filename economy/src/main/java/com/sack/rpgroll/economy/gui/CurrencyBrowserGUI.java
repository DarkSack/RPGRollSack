package com.sack.rpgroll.economy.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.economy.currency.Currency;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class CurrencyBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "monedas";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final CurrencyManager currencyManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private final LangManager lang;
    private List<Currency> currencies = List.of();

    public CurrencyBrowserGUI(Player player, CurrencyManager currencyManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, EconomyMenus.title(BACKGROUND, ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("currency.browser.title"), NamedTextColor.GOLD)), SIZE);
        this.currencyManager = currencyManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public void build() {

        currencies = List.copyOf(currencyManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EconomyMenus.filler());
        }

        for (int i = 0; i < currencies.size() && i < LIST_SLOTS; i++) {

            Currency currency = currencies.get(i);

            setItem(i, new ItemBuilder(parseMaterial(currency.icon()))
                    .setName(ComponentUtils.parse(currency.displayName()))
                    .setLore(lang.component("currency.browser.lore_id", "id", currency.id()),
                            lang.component("currency.browser.lore_symbol", "symbol", currency.symbol()),
                            currency.isBase() ? lang.component("currency.browser.lore_base") : Component.empty(),
                            lang.component("common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, EconomyMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("currency.browser.new_button")).build()));
        setItem(BACK_SLOT, EconomyMenus.button(ItemBuilder.createCancelButton(lang.raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < currencies.size() && slot < LIST_SLOTS) {
            new CurrencyEditorGUI(player, currencies.get(slot), currencyManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("currency.browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (currencyManager.exists(id)) {
            lang.send(player, "currency.browser.duplicate_id");
            return;
        }
        currencyManager.save(new Currency(id, id, "$", 2, "SUNFLOWER", "GOLD", 0, 0, null, 1.0, false));
    }

    static Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.SUNFLOWER;
        }
    }

}
