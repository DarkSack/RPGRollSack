package com.sack.rpgroll.economy.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.shop.PlayerShop;
import com.sack.rpgroll.economy.shop.ShopManager;
import com.sack.rpgroll.economy.tax.TaxEngine;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Navegador de todas las tiendas de jugador abiertas. */
public class ShopListGUI extends InventoryGUI {

    /** El fondo, en tools/economy/menus.py. */
    public static final String BACKGROUND = "tiendas_lista";

    static final int SIZE = 45;
    static final int MY_SHOP_SLOT = 40;
    static final int CLOSE_SLOT = 44;

    private final ShopManager shopManager;
    private final CurrencyManager currencyManager;
    private final TaxEngine taxEngine;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<PlayerShop> shops = List.of();

    public ShopListGUI(Player player, ShopManager shopManager, CurrencyManager currencyManager, TaxEngine taxEngine,
            ChatPromptManager chatPromptManager) {
        super(player, EconomyMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("shop.list.title"), NamedTextColor.GOLD)), SIZE);
        this.shopManager = shopManager;
        this.currencyManager = currencyManager;
        this.taxEngine = taxEngine;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public void build() {

        shops = shopManager.all().stream().filter(PlayerShop::isOpen).toList();
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EconomyMenus.filler());
        }

        for (int i = 0; i < shops.size() && i < 36; i++) {

            PlayerShop shop = shops.get(i);
            String ownerName = Bukkit.getOfflinePlayer(shop.ownerId()).getName();

            setItem(i, new ItemBuilder(Material.VILLAGER_SPAWN_EGG)
                    .setName(ComponentUtils.parse(shop.name()))
                    .setLore(lang.component("shop.list.lore_owner", "name",
                                    ownerName == null ? lang.raw("shop.list.unknown_owner") : ownerName),
                            lang.component("shop.list.lore_products", "count", shop.listings().size()),
                            lang.component("shop.list.click_enter"))
                    .build());
        }

        setItem(MY_SHOP_SLOT, EconomyMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("shop.list.manage_button")).build()));
        setItem(CLOSE_SLOT, EconomyMenus.button(ItemBuilder.createCancelButton(lang.raw("common.close"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < shops.size() && slot < 36) {
            new ShopViewGUI(player, shops.get(slot), shopManager, currencyManager, this::open, lang).open();
            return;
        }

        if (slot == MY_SHOP_SLOT) {
            List<PlayerShop> mine = shopManager.byOwner(player.getUniqueId());
            PlayerShop shop = mine.isEmpty()
                    ? shopManager.create(player.getUniqueId(), lang.raw("shop.list.default_name", "player", player.getName()),
                            currencyManager.defaultCurrency().id())
                    : mine.get(0);
            new ShopManageGUI(player, shop, shopManager, chatPromptManager, this::open).open();
            return;
        }

        if (slot == CLOSE_SLOT) {
            close();
        }
    }

}
