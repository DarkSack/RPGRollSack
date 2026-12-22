package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.price.Prices;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.traders.arbitrage.ArbitrageAudit;
import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.pricing.DemandService;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.registry.ContentEditor;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import com.sack.rpgroll.traders.stall.StallService;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.trade.Mailbox;
import com.sack.rpgroll.traders.trade.OfferSchedule;
import com.sack.rpgroll.traders.trade.TradeEngine;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Lo que necesitan los menús y el comando. {@code main} ejecuta en el hilo principal. */
public record TradersServices(TraderRegistry registry, TradeEngine engine, OfferSchedule schedule,
                              PricingService pricing, DemandService demand, StockService stock, QuoteBook quotes,
                              TradeTransactionService transactions, Mailbox mailbox, ItemMatcher matcher,
                              ItemFactory items, ItemCodec codec, LangManager lang, TradeStore store,
                              Supplier<CurrencyAdapter> currency, TraderSpawnService spawns, ArbitrageAudit audit,
                              ReputationService reputation, ContractService contracts, OwnItems own, StallService stalls,
                              ContentEditor editor, ChatPromptManager prompts, Executor main) {

    private static final Logger LOG = Logger.getLogger("RPGRoll-Traders");

    /** El jugador, con su descuento (trato con el comerciante y con su facción, y carisma) y el sitio donde está. */
    public Customer customer(Player player, TraderDef trader) {
        return customer(player, trader, null);
    }

    /** Suma lo que rebaja {@code coupon}; null = sin cupón. */
    public Customer customer(Player player, TraderDef trader, OwnItemDef coupon) {
        return new Customer(player.getUniqueId(), reputation.discount(player.getUniqueId(), trader)
                + Prices.discount(player, reputation.priceFaction(trader)) + (coupon == null ? 0 : coupon.discount()),
                player.getLocation());
    }

    /** El mejor cupón que lleva encima; null si ninguno. */
    public OwnItemDef coupon(Player player) {
        return Arrays.stream(player.getInventory().getStorageContents()).flatMap(i -> own.of(i).stream())
                .filter(d -> d.kind() == OwnKind.COUPON).max(Comparator.comparingDouble(OwnItemDef::discount)).orElse(null);
    }

    /** Repone todo lo suyo, también lo de su rotación. */
    public void restock(TraderDef trader) {
        List<TradeDef> trades = new ArrayList<>(registry.tradesOf(trader));
        trades.addAll(registry.poolOf(trader));
        stock.restock(trader.id(), trades);
    }

    /** Los comerciantes que conoce, por nombre. */
    public List<TraderDef> known(UUID player) {
        return reputation.known(player).stream()
                .sorted(Comparator.comparing(t -> MenuIcons.plainName(t.displayName()), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /** Las pilas guardadas en el diario o el buzón; ninguna si ya no se pueden leer. */
    public List<ItemStack> stacks(byte[] bytes) {
        try {
            return codec.decode(bytes);
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    /** Con un decimal como mucho, y sin él si sobra. */
    public static String number(double n) {
        return BigDecimal.valueOf(n).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** El nombre con sus colores; el id si ya no existe. */
    public String name(Target target) {
        return (target.kind() == Target.Kind.TRADER ? registry.trader(target.id()).map(TraderDef::displayName)
                : registry.faction(target.id()).map(FactionDef::displayName)).orElse(target.id());
    }

    /** Cuando responda la base de datos, sigue en el hilo principal; si falla, lo apunta y avisa a {@code who}. */
    public <T> void whenLoaded(CompletableFuture<T> read, CommandSender who, Consumer<T> then) {
        read.whenComplete((value, error) -> main.execute(() -> {
            if (error != null) {
                LOG.log(Level.SEVERE, "No se pudo leer la base de datos", error);
                lang.send(who, "general.storage_error");
            } else {
                then.accept(value);
            }
        }));
    }

    /** Entrega el buzón, lo dice en el chat si hubo algo y llama a {@code after}. */
    public void collectMail(Player player, Runnable after) {
        whenLoaded(mailbox.deliver(player.getUniqueId(), new PlayerTradeInventory(player, matcher), main), player, d -> {
            if (d.delivered() > 0) {
                lang.send(player, "mailbox.collected");
            }
            if (d.left() > 0) {
                lang.send(player, "mailbox.waiting", "count", d.left());
            }
            after.run();
        });
    }
}
