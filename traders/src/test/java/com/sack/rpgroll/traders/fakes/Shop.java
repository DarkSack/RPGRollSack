package com.sack.rpgroll.traders.fakes;

import java.util.HashSet;
import java.util.ArrayList;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.integration.Moments;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.DemandService;
import com.sack.rpgroll.traders.pricing.PriceSources;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.traders.registry.EconomySettings;
import com.sack.rpgroll.traders.registry.TradeParser;
import com.sack.rpgroll.traders.registry.TraderParser;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.trade.OfferSchedule;
import com.sack.rpgroll.traders.trade.TradeEngine;
import com.sack.rpgroll.traders.trade.TradeTransactionService;

import com.sack.rpgroll.traders.model.TraderVisit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** Los servicios de verdad, montados como en TradersPlugin, con el contenido de fábrica y la base en memoria. */
public final class Shop {

    public final MutableClock clock = new MutableClock();
    public final MemoryTradeStore store = new MemoryTradeStore();
    public final StockService stock = new StockService(store, clock, Duration.ofSeconds(15), ZoneOffset.UTC);
    public final QuoteBook quotes = new QuoteBook(clock, Duration.ofSeconds(30));
    public EconomySettings settings = Settings.economy("");
    private final Map<String, TraderDef> traders = new LinkedHashMap<>();
    private final Map<String, TradeDef> trades = new LinkedHashMap<>();
    private final Map<String, FactionDef> factions = new LinkedHashMap<>();
    public final TraderRegistry registry = new TraderRegistry(traders::values, trades::values,
            factions::values, Logger.getAnonymousLogger());
    public final DemandService demand = new DemandService(store, clock, () -> settings);
    public final PriceSources prices = new PriceSources(demand);
    public final OfferSchedule schedule = new OfferSchedule(registry, clock, ZoneOffset.UTC);
    /** Donde avisa el motor. */
    public final Logger log = Logger.getAnonymousLogger();
    public ReputationSettings reputationSettings = ReputationSettings.bundled();
    public List<ReputationService.Change> levelChanges = new ArrayList<>();
    /** Los que tienen todos los jugadores. */
    public final Set<String> permissions = new HashSet<>();
    /** Lo que llevan encima todos los jugadores, para los intercambios que lo piden. */
    public final Set<String> carried = new HashSet<>();
    /** ¿Sigue ahí ese comerciante? */
    public BiPredicate<TraderVisit, Location> attends = (visit, at) -> true;
    public final ReputationService reputation = newReputation();
    /** La que hace en todas partes; vacía = sin RPGRoll-Seasons. */
    public java.util.Optional<String> season = java.util.Optional.empty();
    public final PricingService pricing = new PricingService(() -> settings, registry, stock, schedule, prices,
            c -> "", Moments.NONE);

    public Shop() {
        List.of("cave_goblin", "blacksmith", "farmer", "ember_goblin", "rift_goblin", "player_stand")
                .forEach(id -> traders.put(id, Fixtures.trader(id)));
        List.of("cave_goblin_iron", "cave_goblin_gems", "blacksmith_pickaxe", "farmer_wheat", "farmer_carrot",
                "farmer_potato", "farmer_beetroot", "farmer_bread", "blacksmith_coin_cobre", "blacksmith_coin_oro",
                "blacksmith_coin_plata", "blacksmith_license", "cave_goblin_scrap", "ember_goblin_glowstone", "ember_goblin_gold",
                "ember_goblin_quartz", "rift_goblin_bag", "rift_goblin_chorus", "rift_goblin_map",
                "rift_goblin_pearl")
                .forEach(id -> trades.put(id, Fixtures.trade(id)));
        factions.put("gremio_subterraneo", Fixtures.faction("gremio_subterraneo"));
        registry.reload();
    }

    /** Otro con la misma base, como tras reiniciar. */
    public ReputationService newReputation() {
        return new ReputationService(store, clock, ZoneOffset.UTC, () -> reputationSettings, registry,
                change -> levelChanges.add(change));
    }

    /** Copia el contenido de fábrica a la carpeta de un plugin. */
    public void copyTo(Path data) {
        for (String folder : List.of("traders", "trades")) {
            try (Stream<Path> files = Files.list(Path.of("src/main/resources/" + folder))) {
                Files.createDirectories(data.resolve(folder));
                for (Path f : files.toList()) {
                    Files.copy(f, data.resolve(folder).resolve(f.getFileName()));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** Lo que haya en esa carpeta, como al recargar. */
    public void load(Path data) {
        traders.clear();
        trades.clear();
        read(data.resolve("traders"), new TraderParser()).forEach(t -> traders.put(t.id(), t));
        read(data.resolve("trades"), new TradeParser()).forEach(t -> trades.put(t.id(), t));
        registry.reload();
    }

    private static <T extends RPGContent> List<T> read(Path folder, ContentParser<T> parser) {
        try (Stream<Path> files = Files.list(folder)) {
            List<T> all = new ArrayList<>();
            for (Path f : files.filter(f -> !f.getFileName().toString().startsWith("_")).sorted().toList()) {
                all.add(parser.parse(YamlConfiguration.loadConfiguration(f.toFile())));
            }
            return all;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Añade o sustituye. */
    public Shop put(TradeDef trade) {
        trades.put(trade.id(), trade);
        registry.reload();
        return this;
    }

    public Shop put(TraderDef trader) {
        traders.put(trader.id(), trader);
        registry.reload();
        return this;
    }

    public Shop put(FactionDef faction) {
        factions.put(faction.id(), faction);
        registry.reload();
        return this;
    }

    public TradeEngine engine(CurrencyAdapter currency) {
        return engine(currency, Set::of);
    }

    /** @param disabled claves {@code comerciante/intercambio} que cortó la auditoría */
    public TradeEngine engine(CurrencyAdapter currency, Supplier<Set<String>> disabled) {
        return new TradeEngine(schedule, pricing, stock, () -> currency, FakeItems.factory(), disabled,
                reputation, (player, permission) -> permissions.contains(permission),
                (player, item) -> carried.contains(item.toString()), (visit, at) -> attends.test(visit, at), Moments.of(at -> season, world -> Set.of()), log);
    }

    public TradeTransactionService transactions(CurrencyAdapter currency, double tolerance) {
        return new TradeTransactionService(store, stock, engine(currency), pricing, reputation, quotes, currency,
                FakeItems.factory(), FakeItems.codec(), clock, tolerance);
    }
}
