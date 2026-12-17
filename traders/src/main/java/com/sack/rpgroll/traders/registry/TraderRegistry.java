package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Comerciantes e intercambios cargados, con las referencias entre ellos ya comprobadas. */
public final class TraderRegistry {

    private final Supplier<Collection<TraderDef>> loadTraders;
    private final Supplier<Collection<TradeDef>> loadTrades;
    private final Logger log;
    private volatile Map<String, TraderDef> traders = Map.of();
    private volatile Map<String, TradeDef> trades = Map.of();
    private volatile Map<String, List<TradeDef>> tradesOf = Map.of();
    private volatile Map<String, List<TradeDef>> poolOf = Map.of();

    public TraderRegistry(JavaPlugin plugin, YamlLoader yaml, Logger log) {
        this(managed(plugin, yaml, "traders", "comerciante", new TraderParser()),
                managed(plugin, yaml, "trades", "intercambio", new TradeParser()), log);
    }

    /** Con orígenes propios (pruebas, o contenido que no viene de carpetas). */
    public TraderRegistry(Supplier<Collection<TraderDef>> loadTraders, Supplier<Collection<TradeDef>> loadTrades,
                   Logger log) {
        this.loadTraders = loadTraders;
        this.loadTrades = loadTrades;
        this.log = log;
    }

    private static <T extends com.sack.rpgroll.common.content.RPGContent> Supplier<Collection<T>> managed(
            JavaPlugin plugin, YamlLoader yaml, String folder, String label,
            com.sack.rpgroll.common.content.ContentParser<T> parser) {
        ContentManager<T> manager = new ContentManager<>(plugin, yaml, folder, label, parser) {
        };
        return () -> {
            manager.reload();
            return manager.getAll();
        };
    }

    /** Vuelve a leer las dos carpetas. Un intercambio que no existe se quita de su comerciante con un aviso. */
    public void reload() {
        Map<String, TradeDef> newTrades = new HashMap<>();
        for (TradeDef t : loadTrades.get()) {
            newTrades.put(t.id(), t);
        }
        Map<String, TraderDef> newTraders = new LinkedHashMap<>();
        Map<String, List<TradeDef>> links = new HashMap<>();
        Map<String, List<TradeDef>> pools = new HashMap<>();
        for (TraderDef trader : loadTraders.get()) {
            newTraders.put(trader.id(), trader);
            links.put(trader.id(), resolve(trader, trader.tradeIds(), newTrades));
            pools.put(trader.id(), trader.rotation() == null ? List.of()
                    : resolve(trader, trader.rotation().pool(), newTrades));
        }
        warnAboutSharedStock(newTraders.values(), links, pools);
        trades = Map.copyOf(newTrades);
        traders = java.util.Collections.unmodifiableMap(newTraders);
        tradesOf = Map.copyOf(links);
        poolOf = Map.copyOf(pools);
    }

    private List<TradeDef> resolve(TraderDef trader, List<String> ids, Map<String, TradeDef> trades) {
        List<TradeDef> list = new ArrayList<>();
        for (String id : ids) {
            TradeDef t = trades.get(id);
            if (t == null) {
                log.warning("✘ Comerciante " + trader.id() + ": el intercambio " + id + " no existe; se salta.");
            } else {
                list.add(t);
            }
        }
        return List.copyOf(list);
    }

    /** Un intercambio GLOBAL tiene una sola cuenta: si dos comerciantes la reponen distinto, manda el que se abra. */
    private void warnAboutSharedStock(Collection<TraderDef> traders, Map<String, List<TradeDef>> links,
                                      Map<String, List<TradeDef>> pools) {
        Map<String, TraderDef> first = new HashMap<>();
        for (TraderDef trader : traders) {
            if (trader.stock().scope() != StockScope.GLOBAL) {
                continue;
            }
            Set<TradeDef> all = new LinkedHashSet<>(links.get(trader.id()));
            all.addAll(pools.get(trader.id()));
            for (TradeDef t : all) {
                TraderDef other = t.stock() != null ? null : first.putIfAbsent(t.id(), trader);
                if (other != null && !Objects.equals(other.stock().restock(), trader.stock().restock())) {
                    log.warning("• Intercambio " + t.id() + ": es GLOBAL, pero " + other.id() + " y " + trader.id()
                            + " lo reponen a ritmos distintos. Ponle su propio bloque stock.");
                }
            }
        }
    }

    public Optional<TraderDef> trader(String id) {
        return Optional.ofNullable(traders.get(id));
    }

    public List<TradeDef> tradesOf(TraderDef trader) {
        return tradesOf.getOrDefault(trader.id(), List.of());
    }

    /** Los que pueden salir en su rotación, salgan ahora o no. */
    public List<TradeDef> poolOf(TraderDef trader) {
        return poolOf.getOrDefault(trader.id(), List.of());
    }

    public Optional<TradeDef> trade(String id) {
        return Optional.ofNullable(trades.get(id));
    }

    public Collection<TraderDef> traders() {
        return traders.values();
    }
}
