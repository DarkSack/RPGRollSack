package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.model.SpawnDef;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.RestockRule;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class RegistryTest {

    static TradeDef trade(String id) {
        ItemStackDef one = new ItemStackDef(ItemRef.parse("dirt"), 1);
        return new TradeDef(id, Direction.SELL_TO_PLAYER, List.of(one), List.of(one), 0, "common",
                TradeKind.REPEATABLE, null, null, null, Requirement.NONE, Map.of());
    }

    static TraderDef trader(String id, List<String> trades) {
        return trader(id, new StockRule(StockScope.PLAYER, null, 0), trades, null);
    }

    static TraderDef trader(String id, StockRule stock, List<String> trades, RotationDef rotation) {
        return new TraderDef(id, id, "oficio", null, 1, stock, trades, rotation, Map.of(), BodyDef.PLAIN,
                BodyDef.PLAIN, null, null);
    }

    final List<String> warnings = new ArrayList<>();

    TraderRegistry registry(List<TraderDef> traders, List<TradeDef> trades) {
        return registry(traders, trades, List.of());
    }

    TraderRegistry registry(List<TraderDef> traders, List<TradeDef> trades, List<FactionDef> factions) {
        return registry(traders, trades, factions, plugin -> true);
    }

    TraderRegistry registry(List<TraderDef> traders, List<TradeDef> trades, List<FactionDef> factions,
                            Predicate<String> plugins) {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord r) {
                warnings.add(r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        TraderRegistry registry = new TraderRegistry(() -> List.copyOf(traders), () -> List.copyOf(trades),
                () -> List.copyOf(factions), plugins, log);
        registry.reload();
        return registry;
    }

    /** Apagarlo en integrations.yml, o que no esté: el intercambio no existe para nadie y no se avisa de nada. */
    @Test
    void withoutItsPluginATradeIsHidden() {
        Set<String> on = new HashSet<>();
        TradeDef gear = trade("engranaje");
        gear = new TradeDef(gear.id(), gear.direction(), gear.costs(), gear.result(), 0, "common", gear.kind(), null, null,
                null, new Requirement("no_existe", null, null, null), Map.of("nadie", 1.0), "RPGRoll-Utilities");
        List<TradeDef> trades = List.of(gear, trade("a"));
        TraderDef x = trader("x", new StockRule(StockScope.PLAYER, null, 0), List.of("a", "engranaje"),
                new RotationDef(List.of("engranaje", "a"), 1, Duration.ofDays(1)));
        TraderRegistry r = registry(List.of(x), trades, List.of(), on::contains);
        assertEquals(List.of("a"), r.tradesOf(x).stream().map(TradeDef::id).toList());
        assertEquals(List.of("a"), r.poolOf(x).stream().map(TradeDef::id).toList());
        assertTrue(r.trade("engranaje").isEmpty());
        assertEquals(List.of("a"), r.trades().stream().map(TradeDef::id).toList());
        assertEquals(List.of(), r.reputationProblems(ReputationSettings.bundled()));
        assertEquals(List.of(), warnings);
        assertFalse(r.pluginsChanged());
        on.add("RPGRoll-Utilities"); // arrancó después que Traders
        assertTrue(r.pluginsChanged());
        r.reload();
        assertFalse(r.pluginsChanged());
        assertEquals(List.of("a", "engranaje"), r.tradesOf(x).stream().map(TradeDef::id).toList());
    }

    @Test
    void poolIsCheckedToo() {
        TraderRegistry r = registry(List.of(trader("x", new StockRule(StockScope.PLAYER, null, 0), List.of("a"),
                new RotationDef(List.of("b", "nope"), 1, Duration.ofDays(1)))), List.of(trade("a"), trade("b")));
        TraderDef x = r.trader("x").orElseThrow();
        assertEquals(List.of("b"), r.poolOf(x).stream().map(TradeDef::id).toList());
        assertEquals(List.of("a"), r.tradesOf(x).stream().map(TradeDef::id).toList());
        assertTrue(warnings.stream().anyMatch(w -> w.contains("nope")), warnings.toString());
    }

    @Test
    void globalStockWithTwoRestocksIsWarned() {
        StockRule day = new StockRule(StockScope.GLOBAL, new RestockRule(Duration.ofDays(1), null, null, null, 0), 0);
        StockRule hour = new StockRule(StockScope.GLOBAL, new RestockRule(Duration.ofHours(1), null, null, null, 0), 0);
        registry(List.of(trader("x", day, List.of("a"), null), trader("y", day, List.of("a"), null)),
                List.of(trade("a")));
        assertEquals(List.of(), warnings);
        registry(List.of(trader("x", day, List.of("a"), null), trader("y", hour, List.of("a"), null)),
                List.of(trade("a")));
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("x") && warnings.getFirst().contains("y"), warnings.toString());
    }

    @Test
    void unknownTradeIdIsSkippedWithWarning() {
        TraderRegistry registry = registry(List.of(trader("x", List.of("nope", "ok"))), List.of(trade("ok")));
        TraderDef x = registry.trader("x").orElseThrow();
        assertEquals(List.of("ok"), registry.tradesOf(x).stream().map(TradeDef::id).toList());
        assertTrue(warnings.stream().anyMatch(w -> w.contains("nope")), warnings.toString());
        assertTrue(registry.trade("ok").isPresent());
        assertEquals(1, registry.traders().size());
    }

    static TraderDef inFaction(String id, String faction, SpawnDef spawn, List<String> trades) {
        return new TraderDef(id, id, "oficio", faction, 1, new StockRule(StockScope.PLAYER, null, 0), trades, null,
                Map.of(), BodyDef.PLAIN, BodyDef.PLAIN, spawn, null);
    }

    static TradeDef trade(String id, Requirement requires, Map<String, Double> reputation) {
        TradeDef t = trade(id);
        return new TradeDef(id, t.direction(), t.costs(), t.result(), 0, "common", t.kind(), null, null, null, requires,
                reputation);
    }

    /** Viene de la 0.3.0, donde faction: no hacía nada: el comerciante sigue igual. */
    @Test
    void aTraderWhoseFactionHasNoFileStillLoads() {
        TraderRegistry r = registry(List.of(inFaction("x", "vieja", null, List.of("a")),
                inFaction("y", "gremio", null, List.of("a"))), List.of(trade("a")),
                List.of(new FactionDef("gremio", "Gremio", null)));
        TraderDef x = r.trader("x").orElseThrow();
        assertTrue(r.factionOf(x).isEmpty());
        assertEquals(1, r.tradesOf(x).size());
        assertEquals("gremio", r.factionOf(r.trader("y").orElseThrow()).orElseThrow().id());
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.getFirst().contains("vieja") && warnings.getFirst().contains("x"), warnings.toString());
    }

    @Test
    void aFactionCannotShareItsIdWithATrader() {
        TraderRegistry r = registry(List.of(trader("x", List.of())), List.of(),
                List.of(new FactionDef("x", "X", null), new FactionDef("y", "Y", null)));
        assertTrue(r.faction("x").isEmpty());
        assertEquals(List.of("y"), r.factions().stream().map(FactionDef::id).toList());
        assertTrue(warnings.getFirst().contains("x"), warnings.toString());
    }

    @Test
    void reputationProblemsNameEveryLooseEnd() throws Exception {
        var conditions = SpawnParserTest.trader("faction: gremio\nspawn: {type: WANDERING, faction-reputation: nivel_c}\n");
        TraderRegistry r = registry(
                List.of(inFaction("suelto", null, null, List.of("a", "b")),
                        inFaction("miembro", "gremio", conditions.spawn(), List.of("b"))),
                List.of(trade("a", new Requirement("nivel_a", null, null, null), Map.of("nadie", 1.0, "suelto", 1.0)),
                        trade("b", new Requirement(null, "good", null, null), Map.of("gremio", -1.0))),
                List.of(new FactionDef("gremio", "Gremio", null)));
        ReputationSettings s = ReputationSettingsTest.parse(ReputationSettingsTest.OK
                + "sources: {quests: [{quest: q, target: fantasma, points: 1}, {quest: q, target: gremio, points: 1}]}\n");
        List<String> problems = r.reputationProblems(s);
        assertEquals(5, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("a:") && p.contains("nivel_a")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("a:") && p.contains("nadie")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("b:") && p.contains("suelto")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("miembro") && p.contains("nivel_c")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("fantasma")), problems.toString());
    }

    @Test
    void contractProblemsNameEveryLooseEnd() throws Exception {
        TraderDef lost = SpawnParserTest.trader("board: perdido\n");
        TraderRegistry r = registry(List.of(lost), List.of(), List.of(new FactionDef("gremio", "Gremio", null)));
        ContractSettings c = Settings.contracts("""
                boards: { campo: { daily: 1, weekly: 0, templates: [bien, mal] } }
                templates:
                  bien: { type: DELIVERY, duration: 1h, requires: { reputation: { gremio: good } },
                    variants: { v: { name: B, item: wheat, amount: 1, reward: { reputation: { gremio: 1 } } } } }
                  mal: { type: DELIVERY, duration: 1h, requires: { reputation: { gremio: nivel_x, nadie: good } },
                    variants: { v: { name: M, item: wheat, amount: 1, reward: { reputation: { fantasma: 1 } } } } }
                """);
        List<String> problems = r.contractProblems(c, ReputationSettingsTest.parse(ReputationSettingsTest.OK));
        assertEquals(4, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains(lost.id()) && p.contains("perdido")), problems.toString());
        for (String unknown : List.of("nivel_x", "nadie", "fantasma")) {
            assertTrue(problems.stream().anyMatch(p -> p.contains("mal_v") && p.contains(unknown)), unknown + problems);
        }
    }

    @Test
    void aTraderThatIsOffIsOnlyForTheEditor() {
        TraderDef on = trader("x", List.of("a"));
        TraderDef off = new TraderDef(on.id(), on.displayName(), on.category(), null, 1, on.stock(), on.tradeIds(), null,
                Map.of(), on.body(), on.fallbackBody(), null, null, List.of(), Map.of(), false);
        TraderRegistry r = registry(List.of(off, trader("y", List.of("a"))), List.of(trade("a")));
        assertTrue(r.trader("x").isEmpty());
        assertEquals(List.of("y"), r.traders().stream().map(TraderDef::id).toList());
        assertEquals(List.of("x", "y"), r.all().stream().map(TraderDef::id).toList());
        assertEquals(off, r.any("x").orElseThrow());
        assertEquals(1, r.tradesOf(off).size());
    }
}
