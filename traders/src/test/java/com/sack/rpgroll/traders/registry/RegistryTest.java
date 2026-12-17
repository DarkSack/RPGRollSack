package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import org.junit.jupiter.api.Test;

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
                TradeKind.REPEATABLE, null);
    }

    static TraderDef trader(String id, List<String> trades) {
        return new TraderDef(id, id, "oficio", null, 1, new StockRule(StockScope.PLAYER, null), trades, Map.of(),
                BodyDef.PLAIN, BodyDef.PLAIN, null);
    }

    @Test
    void unknownTradeIdIsSkippedWithWarning() {
        List<String> warnings = new ArrayList<>();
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
        TraderRegistry registry = new TraderRegistry(() -> List.of(trader("x", List.of("nope", "ok"))),
                () -> List.of(trade("ok")), log);
        registry.reload();
        TraderDef x = registry.trader("x").orElseThrow();
        assertEquals(List.of("ok"), registry.tradesOf(x).stream().map(TradeDef::id).toList());
        assertTrue(warnings.stream().anyMatch(w -> w.contains("nope")), warnings.toString());
        assertTrue(registry.trade("ok").isPresent());
        assertEquals(1, registry.traders().size());
    }
}
