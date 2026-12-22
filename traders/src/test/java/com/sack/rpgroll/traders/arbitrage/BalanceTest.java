package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los precios del catálogo salen de una regla (docs/traders/CONTINUAR.md) sobre lo que cobra la tienda de fábrica de
 * Economy. Un intercambio nuevo la cumple o entra en una de las dos listas, con su motivo.
 */
class BalanceTest {

    /** Partes de lo que cobra la tienda: de partida, lo menos y lo más. */
    private record Rule(double base, double min, double max) {
    }

    private static final Rule SELLS = new Rule(0.90, 0.55, 1.80);
    private static final Rule BUYS = new Rule(0.36, 0.18, 0.50);
    /** El contrabandista. */
    private static final Rule SMUGGLES = new Rule(1.30, 0.90, 2.00);

    /** Tienen precio de referencia y no siguen la regla. */
    private static final Map<String, String> EXCEPTIONS = Map.of(
            "farmer_wheat", "de la 0.7.1: es lo primero que vende quien empieza",
            "farmer_carrot", "de la 0.7.1",
            "farmer_potato", "de la 0.7.1",
            "farmer_beetroot", "de la 0.7.1",
            "farmer_bread", "de la 0.7.1",
            "blacksmith_pickaxe", "de la 0.7.1: pide además tres lingotes");

    /** La tienda no los vende: su precio se puso a mano. */
    private static final Map<String, String> UNPRICED = Map.ofEntries(
            Map.entry("blacksmith_coin_cobre", "cambio de moneda"),
            Map.entry("blacksmith_coin_plata", "cambio de moneda"),
            Map.entry("blacksmith_coin_oro", "cambio de moneda"),
            Map.entry("blacksmith_license", "propio, de precio fijo"),
            Map.entry("collector_heart", "la tienda no lo vende"),
            Map.entry("collector_sniffer_egg", "la tienda no lo vende"),
            Map.entry("collector_pigstep", "la tienda no lo vende"),
            Map.entry("smuggler_seal", "propio"),
            Map.entry("fisher_cod", "la tienda no vende pescado crudo"),
            Map.entry("fisher_salmon", "la tienda no vende pescado crudo"),
            Map.entry("fisher_pufferfish", "la tienda no vende pescado crudo"),
            Map.entry("fisher_tropical_fish", "la tienda no vende pescado crudo"),
            Map.entry("cartographer_merchant_compass", "propio"),
            Map.entry("cartographer_globe", "solo sale de comerciar"),
            Map.entry("engineer_circuit", "de RPGRoll-Utilities"),
            Map.entry("engineer_motor", "de RPGRoll-Utilities"),
            Map.entry("armorer_trim_coast", "solo sale explorando"),
            Map.entry("armorer_trim_sentry", "solo sale explorando"),
            Map.entry("armorer_trim_dune", "solo sale explorando"),
            Map.entry("archaeologist_sherd_angler", "solo sale excavando"),
            Map.entry("archaeologist_sherd_prize", "solo sale excavando"),
            Map.entry("archaeologist_sherd_skull", "solo sale excavando"),
            Map.entry("archaeologist_sherd_snort", "solo sale excavando"),
            Map.entry("archaeologist_sherd_heart", "solo sale excavando"),
            Map.entry("archaeologist_sherd_howl", "solo sale excavando"));

    private final Shop shop = new Shop();

    /** Lo que cuesta una unidad de cada cosa en la tienda, sin descuentos. */
    private static Map<String, Double> reference() {
        Map<String, Double> out = new HashMap<>();
        for (Edge e : ArbitrageAuditTest.factoryShop(0)) {
            if (!e.output().startsWith(Edge.MONEY)) {
                out.merge(e.output(), e.inputs().values().iterator().next() / e.amount(), Math::min);
            }
        }
        return out;
    }

    private static List<ItemStackDef> goods(TradeDef t) {
        return t.direction() == Direction.SELL_TO_PLAYER ? t.result() : t.costs();
    }

    private static Rule rule(TradeDef t) {
        return t.direction() == Direction.BUY_FROM_PLAYER ? BUYS : t.id().startsWith("smuggler_") ? SMUGGLES : SELLS;
    }

    /** Como mucho un 3 % de diferencia: los precios van redondeados. */
    private static List<String> problems(TradeDef t, double price) {
        List<String> out = new ArrayList<>();
        PriceDef p = t.price();
        Rule r = rule(t);
        if (Math.abs(p.base() / price - r.base()) > 0.03 * r.base()) {
            out.add(t.id() + ": base " + p.base() + ", y la regla da " + price * r.base());
        }
        if (p.min() < 0.97 * price * r.min()) {
            out.add(t.id() + ": min " + p.min() + ", y la regla da " + price * r.min());
        }
        if (p.max() > 1.03 * price * r.max()) {
            out.add(t.id() + ": max " + p.max() + ", y la regla da " + price * r.max());
        }
        return out;
    }

    @Test
    void everyPriceFollowsTheRule() {
        Map<String, Double> reference = reference();
        assertTrue(reference.size() > 300, "referencias: " + reference.size());
        List<String> problems = new ArrayList<>();
        Set<String> exceptions = new HashSet<>();
        Set<String> unpriced = new HashSet<>();
        for (TradeDef t : shop.registry.trades()) {
            if (t.price() == null) {
                continue;
            }
            Double each = goods(t).size() == 1 ? reference.get(goods(t).getFirst().ref().toString()) : null;
            if (each == null) {
                unpriced.add(t.id());
            } else if (EXCEPTIONS.containsKey(t.id())) {
                exceptions.add(t.id());
            } else {
                problems.addAll(problems(t, each * goods(t).getFirst().amount()));
                if (!(t.direction() == Direction.SELL_TO_PLAYER ? t.costs() : t.result()).isEmpty()) {
                    problems.add(t.id() + ": además de dinero mueve ítems, y la regla no los cuenta");
                }
            }
        }
        assertEquals(List.of(), problems);
        assertEquals(EXCEPTIONS.keySet(), exceptions);
        assertEquals(UNPRICED.keySet(), unpriced);
    }

    /** Lo que mantiene el negocio cerrado: nadie paga por algo más de lo que cuesta, en el peor caso, en otra parte. */
    @Test
    void theRuleLeavesNoGain() {
        double shopPaysAtMost = 0.25 * 1.25;
        assertTrue(BUYS.max() * 1.03 < SELLS.min() * 0.97);
        assertTrue(BUYS.max() * 1.03 < SMUGGLES.min() * 0.97);
        assertTrue(BUYS.max() * 1.03 < 0.75, "comprar en la tienda con todo el carisma");
        assertTrue(shopPaysAtMost < SELLS.min() * 0.97);
    }
}
