package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.logging.Logger;

/** Comerciantes e intercambios cargados, con las referencias entre ellos ya comprobadas. */
public final class TraderRegistry {

    private final Supplier<Collection<TraderDef>> loadTraders;
    private final Supplier<Collection<TradeDef>> loadTrades;
    private final Supplier<Collection<FactionDef>> loadFactions;
    private final Predicate<String> plugins;
    private final Logger log;
    /** Con los apagados. */
    private volatile Map<String, TraderDef> all = Map.of();
    private volatile Map<String, TraderDef> traders = Map.of();
    private volatile Map<String, TradeDef> trades = Map.of();
    private volatile Map<String, FactionDef> factions = Map.of();
    private volatile Map<String, List<TradeDef>> tradesOf = Map.of();
    private volatile Map<String, List<TradeDef>> poolOf = Map.of();

    /** Los plugins que piden los intercambios y si estaban al cargar. */
    private volatile Map<String, Boolean> asked = Map.of();

    /** @param plugins con cuáles se puede contar; los intercambios que piden otro no existen */
    public TraderRegistry(JavaPlugin plugin, YamlLoader yaml, Predicate<String> plugins, Logger log) {
        this(managed(plugin, yaml, "traders", "comerciante", new TraderParser(), false),
                managed(plugin, yaml, "trades", "intercambio", new TradeParser(), false),
                managed(plugin, yaml, "factions", "facción", new FactionParser(), true), plugins, log);
    }

    /** Con orígenes propios y todos los plugins puestos. */
    public TraderRegistry(Supplier<Collection<TraderDef>> loadTraders, Supplier<Collection<TradeDef>> loadTrades,
                   Supplier<Collection<FactionDef>> loadFactions, Logger log) {
        this(loadTraders, loadTrades, loadFactions, plugin -> true, log);
    }

    /** Con orígenes propios (pruebas, o contenido que no viene de carpetas). */
    public TraderRegistry(Supplier<Collection<TraderDef>> loadTraders, Supplier<Collection<TradeDef>> loadTrades,
                   Supplier<Collection<FactionDef>> loadFactions, Predicate<String> plugins, Logger log) {
        this.loadTraders = loadTraders;
        this.loadTrades = loadTrades;
        this.loadFactions = loadFactions;
        this.plugins = plugins;
        this.log = log;
    }

    private static <T extends com.sack.rpgroll.common.content.RPGContent> Supplier<Collection<T>> managed(
            JavaPlugin plugin, YamlLoader yaml, String folder, String label,
            com.sack.rpgroll.common.content.ContentParser<T> parser, boolean optional) {
        ContentManager<T> manager = new ContentManager<>(plugin, yaml, folder, label, parser) {
            @Override
            protected boolean optionalContent() {
                return optional;
            }
        };
        return () -> {
            manager.reload();
            return manager.getAll();
        };
    }

    /** Vuelve a leer las tres carpetas. Un intercambio que no existe se quita de su comerciante con un aviso;
     * el que pide un plugin que no está, sin él. */
    public void reload() {
        Map<String, TradeDef> newTrades = new HashMap<>();
        Set<String> hidden = new HashSet<>();
        Map<String, Boolean> newAsked = new HashMap<>();
        for (TradeDef t : loadTrades.get()) {
            if (t.plugin() == null || newAsked.computeIfAbsent(t.plugin(), plugins::test)) {
                newTrades.put(t.id(), t);
            } else {
                hidden.add(t.id());
            }
        }
        Map<String, TraderDef> newTraders = new LinkedHashMap<>();
        Map<String, List<TradeDef>> links = new HashMap<>();
        Map<String, List<TradeDef>> pools = new HashMap<>();
        for (TraderDef trader : loadTraders.get()) {
            newTraders.put(trader.id(), trader);
            links.put(trader.id(), resolve(trader, trader.tradeIds(), newTrades, hidden));
            pools.put(trader.id(), trader.rotation() == null ? List.of()
                    : resolve(trader, trader.rotation().pool(), newTrades, hidden));
        }
        Map<String, TraderDef> enabled = new LinkedHashMap<>(newTraders);
        enabled.values().removeIf(t -> !t.enabled());
        warnAboutSharedStock(enabled.values(), links, pools);
        Map<String, FactionDef> newFactions = new LinkedHashMap<>();
        for (FactionDef f : loadFactions.get()) {
            if (newTraders.containsKey(f.id())) {
                log.warning("✘ Facción " + f.id() + ": ya hay un comerciante con ese id; se salta.");
            } else {
                newFactions.put(f.id(), f);
            }
        }
        for (TraderDef trader : newTraders.values()) {
            if (trader.faction() != null && !newFactions.containsKey(trader.faction())) {
                log.warning("• Comerciante " + trader.id() + ": la facción " + trader.faction()
                        + " no tiene archivo en factions/; cuenta como si no tuviera.");
            }
        }
        factions = java.util.Collections.unmodifiableMap(newFactions);
        trades = Map.copyOf(newTrades);
        asked = Map.copyOf(newAsked);
        all = java.util.Collections.unmodifiableMap(newTraders);
        traders = java.util.Collections.unmodifiableMap(enabled);
        tradesOf = Map.copyOf(links);
        poolOf = Map.copyOf(pools);
    }

    /** ¿Ha arrancado o se ha ido alguno desde que se cargó? */
    public boolean pluginsChanged() {
        return asked.entrySet().stream().anyMatch(e -> plugins.test(e.getKey()) != e.getValue());
    }

    private List<TradeDef> resolve(TraderDef trader, List<String> ids, Map<String, TradeDef> trades,
                                   Set<String> hidden) {
        List<TradeDef> list = new ArrayList<>();
        for (String id : ids) {
            TradeDef t = trades.get(id);
            if (t == null && hidden.contains(id)) {
                continue; // no avisar: el contenido de fábrica cuenta con plugins que no todos tienen
            }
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

    /** Vacío también si está apagado. */
    public Optional<TraderDef> trader(String id) {
        return Optional.ofNullable(traders.get(id));
    }

    /** Esté encendido o no. */
    public Optional<TraderDef> any(String id) {
        return Optional.ofNullable(all.get(id));
    }

    /** Con los apagados, para el editor. */
    public Collection<TraderDef> all() {
        return all.values();
    }

    public Collection<TradeDef> trades() {
        return trades.values();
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

    public Optional<FactionDef> faction(String id) {
        return Optional.ofNullable(factions.get(id));
    }

    /** Vacío si no tiene, o si su facción no tiene archivo. */
    public Optional<FactionDef> factionOf(TraderDef trader) {
        return trader.faction() == null ? Optional.empty() : faction(trader.faction());
    }

    public Collection<FactionDef> factions() {
        return factions.values();
    }

    /** Lo que nombra un nivel, un comerciante o una facción que no existe: textos para la consola. */
    public List<String> reputationProblems(ReputationSettings s) {
        List<String> out = new ArrayList<>();
        for (TradeDef t : trades.values()) {
            for (String level : Stream.of(t.requires().reputation(), t.requires().factionReputation())
                    .filter(Objects::nonNull).distinct().toList()) {
                if (s.level(level).isEmpty()) {
                    out.add("Intercambio " + t.id() + ": pide el nivel " + level
                            + ", que no está en reputation.yml. Queda bloqueado para todos.");
                }
            }
            for (String target : t.reputation().keySet()) {
                if (!known(target)) {
                    out.add("Intercambio " + t.id() + ": da reputación con " + target
                            + ", que no es un comerciante ni una facción. No cuenta.");
                }
            }
        }
        for (TraderDef trader : traders.values()) {
            SpawnConditions.FactionNeed need = trader.spawn() == null ? null : trader.spawn().conditions().factionNeed();
            if (need != null && (s.level(need.level()).isEmpty() || faction(need.faction()).isEmpty())) {
                out.add("Comerciante " + trader.id() + ": para aparecer pide el nivel " + need.level() + " con "
                        + need.faction() + ", y uno de los dos no existe. No aparecerá solo.");
            }
            if (factionOf(trader).isEmpty()) {
                Stream.concat(tradesOf(trader).stream(), poolOf(trader).stream()).distinct()
                        .filter(t -> t.requires().factionReputation() != null)
                        .forEach(t -> out.add("Intercambio " + t.id() + ": pide faction-reputation, y " + trader.id()
                                + " no tiene facción. Con él queda bloqueado para todos."));
            }
        }
        for (ReputationSettings.QuestRule q : s.quests()) {
            if (!known(q.target())) {
                out.add("reputation.yml: la misión " + q.quest() + " da reputación con " + q.target()
                        + ", que no es un comerciante ni una facción. No cuenta.");
            }
        }
        return out;
    }

    /** Lo que nombran los contratos y no existe, y los comerciantes con un tablero que no está: textos para la consola. */
    public List<String> contractProblems(ContractSettings contracts, ReputationSettings s) {
        List<String> out = new ArrayList<>();
        for (TraderDef t : traders.values()) {
            if (t.board() != null && !contracts.boards().containsKey(t.board())) {
                out.add("Comerciante " + t.id() + ": su tablero " + t.board()
                        + " no está en contracts.yml. Su tienda sale sin él.");
            }
        }
        for (ContractDef c : contracts.contracts()) {
            c.levels().forEach((id, level) -> {
                if (!known(id) || s.level(level).isEmpty()) {
                    out.add("Encargo " + c.id() + ": pide el nivel " + level + " con " + id
                            + ", y uno de los dos no existe. Queda bloqueado para todos.");
                }
            });
            c.reward().reputation().keySet().stream().filter(id -> !known(id)).forEach(id ->
                    out.add("Encargo " + c.id() + ": da reputación con " + id
                            + ", que no es un comerciante ni una facción. No cuenta."));
        }
        return out;
    }

    private boolean known(String id) {
        return all.containsKey(id) || factions.containsKey(id);
    }

    public Collection<TraderDef> traders() {
        return traders.values();
    }
}
