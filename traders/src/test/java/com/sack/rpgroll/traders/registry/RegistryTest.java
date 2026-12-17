package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class RegistryTest {

    static TradeDef trade(String id) {
        ItemStackDef one = new ItemStackDef(ItemRef.parse("dirt"), 1);
        return new TradeDef(id, Direction.SELL_TO_PLAYER, List.of(one), List.of(one), 0, "common",
                TradeKind.REPEATABLE, null, null, null);
    }

    static TraderDef trader(String id, List<String> trades) {
        return trader(id, new StockRule(StockScope.PLAYER, null, 0), trades, null);
    }

    static TraderDef trader(String id, StockRule stock, List<String> trades, RotationDef rotation) {
        return new TraderDef(id, id, "oficio", null, 1, stock, trades, rotation, Map.of(), BodyDef.PLAIN,
                BodyDef.PLAIN, null);
    }

    final List<String> warnings = new ArrayList<>();

    TraderRegistry registry(List<TraderDef> traders, List<TradeDef> trades) {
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
        TraderRegistry registry = new TraderRegistry(() -> List.copyOf(traders), () -> List.copyOf(trades), log);
        registry.reload();
        return registry;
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
}
