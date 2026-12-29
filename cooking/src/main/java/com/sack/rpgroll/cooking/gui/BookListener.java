package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.station.StationService;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.function.Predicate;

/** Lo que se usa con clic derecho en la mano: el recetario, el mortero y la bolsa se abren, y una página se lee. */
public final class BookListener implements Listener {

    private final CookingServices s;
    private final Predicate<Block> opens;

    /** @param opens si un clic en ese bloque hace algo por sí solo, como abrir un cofre */
    public BookListener(CookingServices s, Predicate<Block> opens) {
        this.s = s;
        this.opens = opens;
    }

    // Un clic al aire llega ya «cancelado» porque no hay bloque: se mira el ítem y, si hay bloque, el bloque.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        boolean block = e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (!block && e.getAction() != Action.RIGHT_CLICK_AIR || e.getHand() != EquipmentSlot.HAND
                || e.useItemInHand() == Event.Result.DENY || !e.getPlayer().hasPermission("rpgcooking.use")
                || block && (e.useInteractedBlock() == Event.Result.DENY || opens.test(e.getClickedBlock()))) {
            return;
        }
        CookItem item = CookingItems.id(e.getItem()).flatMap(s.content()::item).orElse(null);
        if (item == null || item.kind() != ItemKind.BOOK && item.kind() != ItemKind.PAGE && item.kind() != ItemKind.BAG
                && !StationService.MORTAR.equals(item.utensil())) {
            return;
        }
        e.setCancelled(true);
        Player player = e.getPlayer();
        switch (item.kind()) {
            case BOOK -> new BookMenu(player, s, BookMenu.Section.ALL, false).open();
            case PAGE -> s.content().taughtBy(item).ifPresent(recipe -> learn(player, e.getItem(), recipe));
            case BAG -> {
                if (s.bags().inside(e.getItem()).isPresent()) {
                    new BagMenu(player, s).open();
                } else {
                    s.lang().send(player, "bag.locked");
                }
            }
            default -> new MortarMenu(player, s).open();
        }
    }

    private void learn(Player player, ItemStack page, Recipe recipe) {
        if (s.cooks().chefs().chef(player.getUniqueId()).isEmpty()) {
            s.lang().send(player, "chef.loading");
        } else if (s.cooks().knows(player, recipe) || !s.cooks().chefs().learn(player.getUniqueId(), recipe.id())) {
            s.lang().send(player, "chef.already", "dish", s.name(recipe.output()));
        } else {
            page.setAmount(page.getAmount() - 1);
            s.lang().send(player, "chef.learned", "dish", s.name(recipe.output()));
        }
    }
}
