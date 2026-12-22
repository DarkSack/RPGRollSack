package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.arbitrage.TradeEdges;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.integration.Moments;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.stock.StockService;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** Arma la oferta de un comerciante para un jugador: qué intercambios, a qué precio y con cuánto stock. */
public final class TradeEngine {

    private final OfferSchedule schedule;
    private final PricingService pricing;
    private final StockService stock;
    private final Supplier<CurrencyAdapter> currency;
    private final ItemFactory items;
    private final Supplier<Set<String>> disabled;
    private final ReputationService reputation;
    private final BiPredicate<UUID, String> permission;
    private final BiPredicate<UUID, ItemRef> carries;
    private final BiPredicate<TraderVisit, Location> attends;
    private final Moments moments;
    private final Logger log;
    private final Set<String> warned = new HashSet<>();

    /**
     * @param disabled claves {@code comerciante/intercambio} que cortó la auditoría de arbitraje
     * @param permission ¿tiene el jugador ese permiso?
     * @param attends    ¿sigue ahí ese comerciante, para quien está en ese sitio?
     */
    public TradeEngine(OfferSchedule schedule, PricingService pricing, StockService stock,
                       Supplier<CurrencyAdapter> currency, ItemFactory items, Supplier<Set<String>> disabled,
                       ReputationService reputation, BiPredicate<UUID, String> permission,
                       BiPredicate<UUID, ItemRef> carries, BiPredicate<TraderVisit, Location> attends,
                       Moments moments, Logger log) {
        this.schedule = schedule;
        this.pricing = pricing;
        this.stock = stock;
        this.currency = currency;
        this.items = items;
        this.disabled = disabled;
        this.reputation = reputation;
        this.permission = permission;
        this.carries = carries;
        this.attends = attends;
        this.moments = moments;
        this.log = log;
    }

    public List<OfferView> offers(Customer customer, TraderVisit visit) {
        List<OfferView> out = new ArrayList<>();
        for (TradeDef trade : schedule.trades(visit.trader())) {
            int remaining = stock.remaining(visit, trade, customer.id());
            OptionalDouble price = pricing.price(visit, trade, customer);
            List<TradeNeed> missing = missing(visit, trade, customer);
            if (trade.kind() == TradeKind.UNLOCKABLE && !missing.isEmpty()) {
                continue;
            }
            OfferState state;
            if (disabled(visit, trade) || broken(trade) || trade.price() != null && price.isEmpty()) {
                state = OfferState.BROKEN;
            } else if (!missing.isEmpty()) {
                state = OfferState.LOCKED;
            } else if (price.orElse(0) > 0 && !currency.get().available()) {
                state = OfferState.NO_CURRENCY;
            } else if (remaining < 1) {
                state = OfferState.SOLD_OUT;
            } else {
                state = OfferState.AVAILABLE;
            }
            out.add(new OfferView(trade, state, price, remaining,
                    stock.restockAt(visit, trade, customer.id()), pricing.special(visit.trader(), trade), missing));
        }
        return out;
    }

    /** ¿Sigue ese comerciante ofreciendo ese intercambio, tal cual? No, si la rotación cambió, se recargó el YAML o se cortó. */
    public boolean offered(TraderVisit visit, TradeDef trade) {
        return schedule.trades(visit.trader()).contains(trade) && !disabled(visit, trade);
    }

    /** ¿Puede atender a quien está en {@code at}? No, si se fue o el jugador cambió de mundo con el menú abierto. */
    public boolean attends(TraderVisit visit, Location at) {
        return attends.test(visit, at);
    }

    /** Lo que le falta al jugador para este intercambio; vacía = puede. Un nivel que no existe le falta a todos. */
    public List<TradeNeed> missing(TraderVisit visit, TradeDef trade, Customer customer) {
        UUID player = customer.id();
        TraderDef trader = visit.trader();
        if (reputation.closed(player, trader)) {
            return List.of(new TradeNeed(TradeNeed.Kind.CLOSED, ""));
        }
        Requirement r = trade.requires();
        List<TradeNeed> out = new ArrayList<>();
        if (r.reputation() != null && !reputation.atLeast(player, Target.trader(trader.id()), r.reputation())) {
            out.add(new TradeNeed(TradeNeed.Kind.REPUTATION, r.reputation()));
        }
        if (r.factionReputation() != null && (trader.faction() == null
                || !reputation.atLeast(player, Target.faction(trader.faction()), r.factionReputation()))) {
            out.add(new TradeNeed(TradeNeed.Kind.FACTION_REPUTATION, r.factionReputation()));
        }
        if (r.permission() != null && !permission.test(player, r.permission())) {
            out.add(new TradeNeed(TradeNeed.Kind.PERMISSION, r.permission()));
        }
        if (r.item() != null && (!exists(r.item(), trade, "Nadie puede hacerlo") || !carries.test(player, r.item()))) {
            out.add(new TradeNeed(TradeNeed.Kind.ITEM, r.item().toString()));
        }
        if (!r.seasons().isEmpty() && moments.season(customer.at()).filter(r.seasons()::contains).isEmpty()) {
            out.add(new TradeNeed(TradeNeed.Kind.SEASON, String.join(",", new TreeSet<>(r.seasons()))));
        }
        return out;
    }

    private boolean disabled(TraderVisit visit, TradeDef trade) {
        return disabled.get().contains(TradeEdges.key(visit.trader(), trade));
    }

    private boolean broken(TradeDef trade) {
        for (ItemStackDef d : Stream.concat(trade.costs().stream(), trade.result().stream()).toList()) {
            if (!exists(d.ref(), trade, "Sale desactivado")) {
                return true;
            }
        }
        return false;
    }

    /** Avisa una sola vez por intercambio: hacerlo en cada apertura del menú llenaría la consola. */
    private boolean exists(ItemRef ref, TradeDef trade, String otherwise) {
        if (items.create(ref, 1).isPresent()) {
            return true;
        }
        if (warned.add(trade.id())) {
            log.warning("✘ Intercambio " + trade.id() + ": no se puede crear " + ref + " (¿falta el módulo o el id?). "
                    + otherwise + ".");
        }
        return false;
    }

    /** Su icono propio; vacío si no lleva o no se puede crear, que se avisa una sola vez. */
    public Optional<ItemStack> icon(TraderDef trader) {
        if (trader.icon() == null) {
            return Optional.empty();
        }
        Optional<ItemStack> icon = items.create(trader.icon(), 1);
        if (icon.isEmpty() && warned.add("icon:" + trader.id())) {
            log.warning("✘ Comerciante " + trader.id() + ": su icono " + trader.icon() + " no existe (¿falta el módulo o el"
                    + " id?). Se usa lo primero que ofrece.");
        }
        return icon;
    }

    /** Tras /rpgtraders reload, volver a avisar de lo que siga roto. */
    public void forgetWarnings() {
        warned.clear();
    }
}
