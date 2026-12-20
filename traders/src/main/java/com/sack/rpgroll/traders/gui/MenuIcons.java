package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.trade.OfferView;
import com.sack.rpgroll.traders.trade.TradeNeed;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Iconos y textos compartidos por los menús. */
final class MenuIcons {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private MenuIcons() {
    }

    /** La hora; con el día, si no es hoy. */
    static String time(Instant when) {
        ZonedDateTime at = when.atZone(ZoneId.systemDefault());
        return (at.toLocalDate().equals(LocalDate.now(at.getZone())) ? HOUR : DAY).format(at);
    }

    /**
     * Todos los menús cancelan cualquier clic y solo actúan con el izquierdo: el único que llega igual desde
     * Bedrock (Geyser) y el que no mueve pilas con mayúsculas ni teclas numéricas.
     */
    static boolean leftClick(InventoryClickEvent event) {
        event.setCancelled(true);
        return event.getClick() == ClickType.LEFT;
    }

    static Component title(TradersServices s, String key, TraderDef trader) {
        return s.lang().component(key, "trader", trader.displayName(), "name", plainName(trader.displayName()));
    }

    /** El nombre sin sus colores. */
    static String plainName(String name) {
        return PlainTextComponentSerializer.plainText().serialize(ComponentUtils.parse(name));
    }

    static Component plain(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    static ItemStack icon(Material material, Component name, List<Component> lore) {
        // El icono de un nivel lo escribe el admin, y hay materiales sin ítem (agua, fuego).
        ItemStack item = ItemStack.of(material.isItem() ? material : Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(name));
        meta.lore(lore.stream().map(MenuIcons::plain).toList());
        meta.addItemFlags(ItemFlag.values()); // el daño de una espada, lo vacío de un saco…
        item.setItemMeta(meta);
        return item;
    }

    static Component name(TradersServices s, ItemRef ref) {
        return s.items().create(ref, 1).map(ItemStack::effectiveName).orElse(Component.text(ref.toString()));
    }

    /** Lo que se ve del intercambio: el primer resultado (o lo primero que se entrega, si solo se cobra dinero). */
    static ItemStack offerItem(TradersServices s, TradeDef trade) {
        ItemStackDef shown = !trade.result().isEmpty() ? trade.result().get(0) : trade.costs().get(0);
        return s.items().create(shown.ref(), shown.amount()).orElseGet(() -> ItemStack.of(Material.BARRIER));
    }

    /** Qué se da, qué se recibe y el dinero, multiplicado por {@code times}. */
    static List<Component> terms(TradersServices s, OfferView offer, int times) {
        TradeDef trade = offer.trade();
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("shop.you_give"));
        for (ItemStackDef c : trade.costs()) {
            lore.add(s.lang().component("shop.line", "amount", c.amount() * times, "item", name(s, c.ref())));
        }
        boolean money = trade.price() != null && offer.unitPrice().isPresent();
        String price = money ? s.currency().get().format(trade.price().currency(), offer.unitPrice().getAsDouble() * times) : "";
        if (money && trade.direction() == Direction.SELL_TO_PLAYER) {
            lore.add(s.lang().component("shop.price_pay", "price", price));
        }
        lore.add(s.lang().component("shop.you_get"));
        for (ItemStackDef r : trade.result()) {
            lore.add(s.lang().component("shop.line", "amount", r.amount() * times, "item", name(s, r.ref())));
        }
        if (money && trade.direction() == Direction.BUY_FROM_PLAYER) {
            lore.add(s.lang().component("shop.price_get", "price", price));
        }
        offer.special().ifPresent(special -> lore.add(s.lang().component(
                trade.direction() == Direction.SELL_TO_PLAYER ? "shop.special" : "shop.special_sell",
                "percent", Math.round(special.discount() * 100), "time", time(special.until()))));
        return lore;
    }

    /** Lo que le falta al jugador, dicho para él. */
    static Component need(TradersServices s, TraderDef trader, TradeNeed need) {
        return switch (need.kind()) {
            case REPUTATION -> level(s, Target.trader(trader.id()), need.detail());
            case FACTION_REPUTATION -> s.registry().factionOf(trader)
                    .map(f -> level(s, Target.faction(f.id()), need.detail()))
                    .orElseGet(() -> s.lang().component("shop.broken"));
            case PERMISSION -> s.lang().component("shop.needs_permission");
            case CLOSED -> s.lang().component("shop.hostile");
        };
    }

    /** Un nivel que no existe no lo puede cumplir nadie: es cosa del admin, no del jugador. */
    static Component level(TradersServices s, Target target, String id) {
        return s.reputation().named(id).map(l -> s.lang().component("shop.needs_reputation", "level", l.name(),
                "target", s.name(target))).orElseGet(() -> s.lang().component("shop.broken"));
    }

    /** Añade líneas tras el lore que ya tenga el ítem (la rareza de RPGRoll-Items, por ejemplo). */
    static ItemStack withLore(ItemStack item, List<Component> lore) {
        ItemMeta meta = item.getItemMeta();
        List<Component> all = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
        lore.stream().map(MenuIcons::plain).forEach(all::add);
        meta.lore(all);
        item.setItemMeta(meta);
        return item;
    }
}
