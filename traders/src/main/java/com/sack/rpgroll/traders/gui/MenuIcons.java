package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.trade.OfferState;
import com.sack.rpgroll.traders.trade.OfferView;
import com.sack.rpgroll.traders.trade.TradeNeed;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Iconos y textos compartidos por los menús. */
public final class MenuIcons {

    private static final Set<String> SEASONS = Set.of("spring", "summer", "autumn", "winter");

    private MenuIcons() {
    }

    /** «1 d 2 h», «3 h 20 min», «5 min» o «<1 min», hacia arriba: igual en los tres idiomas. */
    public static String span(Duration d) {
        if (d.toSeconds() < 60) {
            return "<1 min";
        }
        long minutes = (d.toSeconds() + 59) / 60;
        long days = minutes / 1440;
        long hours = minutes / 60 % 24;
        String out = (days > 0 ? days + " d " : "") + (hours > 0 ? hours + " h " : "")
                + (days == 0 && minutes % 60 > 0 ? minutes % 60 + " min" : "");
        return out.trim();
    }

    /** Cuánto falta. No la hora: la del servidor no es la del jugador. */
    public static String until(Instant when) {
        return span(Duration.between(Instant.now(), when));
    }

    static String ago(long millis) {
        return span(Duration.ofMillis(System.currentTimeMillis() - millis));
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

    public static Component plain(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    static ItemStack icon(Material material, Component name, List<Component> lore) {
        // El icono de un nivel lo escribe el admin, y hay materiales sin ítem (agua, fuego).
        return named(ItemStack.of(material.isItem() ? material : Material.PAPER), name, lore);
    }

    /** {@code item} con otro nombre y otro lore. */
    static ItemStack named(ItemStack item, Component name, List<Component> lore) {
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

    static Component name(TraderDef trader) {
        return ComponentUtils.parse(trader.displayName());
    }

    /** Un comerciante en una lista: se le reconoce por su icono o por lo primero que ofrece. */
    static ItemStack trader(TradersServices s, TraderDef trader, List<Component> lore) {
        ItemStack item = s.engine().icon(trader).or(() -> Stream.concat(s.registry().tradesOf(trader).stream(),
                s.registry().poolOf(trader).stream()).findFirst().map(t -> offerItem(s, t))).orElse(null);
        if (item == null) {
            return icon(Material.PAPER, name(trader), lore);
        }
        item.setAmount(1);
        return named(item, name(trader), lore);
    }

    /**
     * Una oferta de {@code trader}, en gris si no se puede hacer.
     *
     * @param shop en su tienda: dice lo que queda y se puede pulsar para comprar; si no, para comparar
     */
    static ItemStack offer(TradersServices s, TraderDef trader, OfferView offer, boolean shop) {
        List<Component> lore = new ArrayList<>(terms(s, offer, 1));
        if (shop && offer.remaining() < Integer.MAX_VALUE && offer.state() == OfferState.AVAILABLE) {
            lore.add(s.lang().component("shop.remaining", "count", offer.remaining()));
        }
        state(s, trader, offer, lore);
        if (!shop) {
            lore.add(s.lang().component("compare.click"));
        } else if (offer.state() == OfferState.AVAILABLE) {
            lore.add(s.lang().component("shop.click"));
        }
        ItemStack item = offerItem(s, offer.trade());
        return offer.state() == OfferState.AVAILABLE ? withLore(item, lore)
                : icon(Material.GRAY_DYE, item.effectiveName(), lore);
    }

    /** Por qué no se puede hacer ahora; nada si se puede. */
    static void state(TradersServices s, TraderDef trader, OfferView offer, List<Component> lore) {
        switch (offer.state()) {
            case AVAILABLE -> {
            }
            case SOLD_OUT -> lore.add(offer.restockAt().isPresent()
                    ? s.lang().component("shop.sold_out", "time", until(offer.restockAt().get()))
                    : s.lang().component("shop.sold_out_never"));
            case NO_CURRENCY -> lore.add(s.lang().component("shop.no_currency"));
            case LOCKED -> offer.missing().forEach(need -> lore.add(need(s, trader, need)));
            case BROKEN -> lore.add(s.lang().component("shop.broken"));
        }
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
                "percent", Math.round(special.discount() * 100), "time", until(special.until()))));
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
            case ITEM -> s.lang().component("shop.needs_item", "item", name(s, ItemRef.parse(need.detail())));
            case SEASON -> s.lang().component("shop.needs_season", "season", seasons(s, need.detail()));
            case CLOSED -> s.lang().component("shop.hostile");
        };
    }

    /** Las de fábrica con su nombre; una propia del servidor, con su id. */
    private static Component seasons(TradersServices s, String ids) {
        return Component.join(JoinConfiguration.commas(true), Arrays.stream(ids.split(","))
                .map(id -> SEASONS.contains(id) ? s.lang().component("season." + id) : Component.text(id)).toList());
    }

    /** Un nivel que no existe no lo puede cumplir nadie: es cosa del admin, no del jugador. */
    static Component level(TradersServices s, Target target, String id) {
        return s.reputation().named(id).map(l -> s.lang().component("shop.needs_reputation", "level", l.name(),
                "target", s.name(target))).orElseGet(() -> s.lang().component("shop.broken"));
    }

    /** Una línea por pila: «- 16 × Pan». */
    static Component line(TradersServices s, ItemStack stack, int amount) {
        Component name = stack.effectiveName();
        return s.lang().component("shop.line", "amount", amount, "item",
                name == null ? stack.getType().name() : name);
    }

    static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
        return item;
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
