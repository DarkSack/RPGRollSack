package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.function.Predicate;

/** El recetario en la mano: clic derecho y se abre. */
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
        if (CookingItems.id(e.getItem()).flatMap(s.content()::item).map(CookItem::kind).filter(ItemKind.BOOK::equals).isPresent()) {
            e.setCancelled(true);
            new BookMenu(e.getPlayer(), s, BookMenu.Section.ALL, false).open();
        }
    }
}
