package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** La caja de texto para buscar un objeto. */
public final class SearchDialog {
    private SearchDialog() {}

    /** Ver {@link TextDialog#show}; {@code current}, la búsqueda de ahora. */
    public static void show(Player player, LangManager lang, ItemStack icon, String current, Executor main, Consumer<String> then) {
        TextDialog.show(player, lang, "menu.indexer.search", "menu.indexer.prompt", "menu.indexer.search_go", icon, current, main, then);
    }
}
