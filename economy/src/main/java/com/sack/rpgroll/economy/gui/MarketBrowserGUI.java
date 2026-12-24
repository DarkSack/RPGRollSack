package com.sack.rpgroll.economy.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.economy.market.MarketEngine;
import com.sack.rpgroll.economy.market.MarketProduct;
import com.sack.rpgroll.economy.market.MarketProductManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class MarketBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "mercado";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final MarketProductManager productManager;
    private final MarketEngine marketEngine;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private final LangManager lang;
    private List<MarketProduct> products = List.of();

    public MarketBrowserGUI(Player player, MarketProductManager productManager, MarketEngine marketEngine,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, EconomyMenus.title(BACKGROUND, ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("market.browser.title"), NamedTextColor.GOLD)), SIZE);
        this.productManager = productManager;
        this.marketEngine = marketEngine;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public void build() {

        products = List.copyOf(productManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EconomyMenus.filler());
        }

        for (int i = 0; i < products.size() && i < LIST_SLOTS; i++) {

            MarketProduct product = products.get(i);
            double price = marketEngine.price(product);

            setItem(i, new ItemBuilder(CurrencyBrowserGUI.parseMaterial(product.icon()))
                    .setName(ComponentUtils.parse(product.displayName()))
                    .setLore(lang.component("currency.browser.lore_id", "id", product.id()),
                            lang.component("market.browser.lore_price", "price", String.format("%.2f", price)),
                            lang.component("market.browser.lore_base", "price", product.basePrice()),
                            lang.component("common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, EconomyMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("market.browser.new_button")).build()));
        setItem(BACK_SLOT, EconomyMenus.button(ItemBuilder.createCancelButton(lang.raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < products.size() && slot < LIST_SLOTS) {
            new MarketEditorGUI(player, products.get(slot), productManager, chatPromptManager, this::open).open();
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
        chatPromptManager.prompt(player, lang.raw("market.browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::productId, this::create));
    }

    private void create(String id) {
        if (productManager.exists(id)) {
            lang.send(player, "market.browser.duplicate_id");
            return;
        }
        productManager.save(new MarketProduct(id, id, "PAPER", null, 10, 0, 0, 1.0, 1.0, 0.25, 0.02, "misc",
                java.util.Map.of()));
    }

}
