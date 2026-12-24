package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.common.menu.PaymentItems;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.registry.ContentEditor.Folder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Lo que comparten los menús del editor. El permiso se mira en cada cambio, no al abrir. */
final class Edits {

    private Edits() {
    }

    /** ¿Tiene {@code rpgtraders.admin.<what>}? Si no, se lo dice. */
    static boolean allowed(TradersServices s, Player player, String what) {
        if (player.hasPermission("rpgtraders.admin." + what)) {
            return true;
        }
        s.lang().send(player, "general.no_permission");
        return false;
    }

    /** Cambia el archivo si puede; si no se guarda, dice por qué. */
    static boolean save(TradersServices s, Player player, Folder folder, String id, Consumer<YamlConfiguration> change) {
        return allowed(s, player, "edit") && saved(s, player, s.editor().edit(folder, id, change));
    }

    static boolean saved(TradersServices s, Player player, Optional<String> error) {
        error.ifPresent(e -> s.lang().send(player, "editor.failed", "error", e));
        return error.isEmpty();
    }

    /** Cierra el menú, pregunta por el chat y sigue con lo que conteste. Con «cancelar» no sigue. */
    static void ask(TradersServices s, Player player, String question, Consumer<String> then) {
        if (allowed(s, player, "edit")) {
            player.closeInventory();
            s.prompts().promptKey(player, question, text -> then.accept(text.trim()));
        }
    }

    static boolean emptyHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        return hand == null || hand.getType() == Material.AIR || hand.getAmount() <= 0;
    }

    /** Lo que lleva en la mano, como se escribe en un intercambio; vacío si Traders no sabe leerlo, y se lo dice. */
    static Optional<Map<String, Object>> held(TradersServices s, Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        // Lo de vanilla tiene que salir igual: un libro con dos encantamientos o una caja llena saldrían vacíos.
        Optional<Map<String, Object>> entry = ItemMatcher.ref(hand).filter(ref -> s.items().create(ref, 1)
                        .filter(made -> !PaymentItems.isPlain(hand) || hand.isSimilar(made)).isPresent())
                .map(ref -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("item", ref.toString());
                    m.put("amount", hand.getAmount());
                    return m;
                });
        if (entry.isEmpty()) {
            s.lang().send(player, "editor.unknown_item");
        }
        return entry;
    }

    /** Un botón pintado en el fondo. */
    static ItemStack button(Material icon, Component name, Component... lore) {
        return TradersMenus.skin().button(MenuIcons.icon(icon, name, List.of(lore)));
    }
}
