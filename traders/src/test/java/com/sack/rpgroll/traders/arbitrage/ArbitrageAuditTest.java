package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.economy.market.MarketProductParser;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.trade.OfferState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class ArbitrageAuditTest {

    static final Path ECONOMY = Path.of("../economy/src/main/resources");

    /** La tienda de fábrica de Economy, con sus valores de fábrica. */
    static List<Edge> factoryShop() {
        return factoryShop(0.25);
    }

    static List<Edge> factoryShop(double maxDiscount) {
        return ServerShopEdges.read(ECONOMY.resolve("server-shop"), product -> {
            try {
                return OptionalDouble.of(new MarketProductParser().parse(YamlConfiguration.loadConfiguration(
                        ECONOMY.resolve("market/" + product.toLowerCase(java.util.Locale.ROOT) + ".yml").toFile()))
                        .basePrice());
            } catch (Exception e) {
                throw new IllegalStateException(product, e);
            }
        }, 0.4, maxDiscount, c -> "");
    }

    final Shop shop = new Shop();
    final CurrencyAdapter currency = new FakeCurrency();
    final Deque<Runnable> async = new ArrayDeque<>();
    final List<String> logged = new ArrayList<>();
    final Logger log = Logger.getAnonymousLogger();
    final ArbitrageAudit audit = new ArbitrageAudit(() -> {
        List<Edge> all = new ArrayList<>(TradeEdges.of(shop.registry, shop.pricing, currency));
        all.addAll(factoryShop());
        return all;
    }, async::add, Runnable::run, () -> shop.settings, log);

    ArbitrageAuditTest() {
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord r) {
                logged.add(r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    List<Cycle> run() {
        List<Cycle> out = new ArrayList<>();
        audit.run(out::addAll);
        while (!async.isEmpty()) {
            async.poll().run();
        }
        return out;
    }

    /** Pan: se compra a 10 y otro comerciante lo paga a 12. Con los descuentos, 6 y 16.8. */
    void plant() {
        shop.put(TradeEdgesTest.sells("bread_out", "bread", 64, 10)).put(TradeEdgesTest.buys("bread_in", "bread", 64, 12))
                .put(TradeEdgesTest.trader("a", List.of("bread_out"), List.of()))
                .put(TradeEdgesTest.trader("b", List.of("bread_in"), List.of()));
    }

    OfferState state(String trader) {
        return shop.engine(currency, audit::disabled).offers(new Customer(UUID.randomUUID(), 0, null),
                new TraderVisit(shop.registry.trader(trader).orElseThrow(), null)).getFirst().state();
    }

    /** Las de recetas.txt. Lo que admite varios ingredientes pasa por uno inventado, que se hace con cualquiera de ellos. */
    static List<Edge> minecraftRecipes() throws IOException {
        Set<Edge> out = new LinkedHashSet<>();
        for (String line : Files.readAllLines(Path.of("src/test/resources/recetas.txt"))) {
            if (line.startsWith("#")) {
                continue;
            }
            String[] sides = line.split(" = ");
            Map<String, Double> in = new HashMap<>();
            for (String part : sides[1].split(" \\+ ")) {
                String[] need = part.split(" ");
                String item = "minecraft:" + need[1];
                if (item.contains("|")) {
                    for (String each : need[1].split("\\|")) {
                        out.add(new Edge(null, null, 0, Map.of("minecraft:" + each, 1.0), item, 1));
                    }
                }
                in.merge(item, Double.parseDouble(need[0]), Double::sum);
            }
            String[] made = sides[0].split(" ");
            out.add(new Edge(made[0], null, 0, in, "minecraft:" + made[0], Double.parseDouble(made[1])));
        }
        return new ArrayList<>(out);
    }

    @Test
    void factoryContentIsClean() throws IOException {
        assertTrue(factoryShop().size() > 100);
        assertEquals(List.of(), run());
        // Con lo que se fabrica en Minecraft. Las recetas de otros módulos se miran en el servidor.
        List<Edge> all = new ArrayList<>(TradeEdges.of(shop.registry, shop.pricing, currency));
        assertTrue(all.stream().anyMatch(e -> "farmer/farmer_bread".equals(e.tradeKey())));
        all.addAll(factoryShop());
        assertTrue(minecraftRecipes().size() > 150);
        all.addAll(minecraftRecipes());
        // Y las de items.yml.
        OwnItemSettings.parse(YamlConfiguration.loadConfiguration(Path.of("src/main/resources/items.yml").toFile()),
                m -> true, m -> true, p -> { }).items().values().stream().filter(d -> d.recipe() != null).forEach(d -> {
                    Map<String, Double> in = new HashMap<>();
                    String.join("", d.recipe().shape()).replace(" ", "").chars().forEach(c ->
                            in.merge("minecraft:" + d.recipe().keys().get((char) c).name().toLowerCase(), 1.0, Double::sum));
                    all.add(new Edge(d.id(), null, 0, in, d.ref().toString(), d.recipe().amount()));
                });
        assertEquals(List.of(), ArbitrageDetector.find(all));
    }

    @Test
    void warnReportsAndDisablesNothing() {
        plant();
        List<Cycle> found = run();
        assertEquals(1, found.size(), found.toString());
        assertEquals(2.8, found.getFirst().gain(), 1e-9);
        assertEquals(Set.of(), audit.disabled());
        assertEquals(OfferState.AVAILABLE, state("b"));
    }

    @Test
    void disableCutsTheTradeThatPays() {
        plant();
        shop.settings = Settings.economy("arbitrage: {on-cycle: disable}");
        assertEquals(1, run().size());
        assertEquals(Set.of("b/bread_in"), audit.disabled());
        assertEquals(OfferState.BROKEN, state("b"));
        assertEquals(OfferState.AVAILABLE, state("a"));
        TraderVisit b = new TraderVisit(shop.registry.trader("b").orElseThrow(), null);
        assertTrue(!shop.engine(currency, audit::disabled).offered(b, shop.registry.trade("bread_in").orElseThrow()));
        assertEquals(1, run().size()); // sigue avisando de por qué está desactivado
        assertEquals(Set.of("b/bread_in"), audit.disabled());

        shop.put(TradeEdgesTest.buys("bread_in", "bread", 64, 1)); // corregido
        assertEquals(List.of(), run());
        assertEquals(Set.of(), audit.disabled());
    }

    /** La primera pasada solo enseña la mejor forma de tostar; cortada esa, la otra también deja ganancia. */
    @Test
    void disablesUntilNoCycleIsLeft() {
        shop.settings = Settings.economy("arbitrage: {on-cycle: disable}");
        List<Edge> edges = List.of(new Edge("c/x", "c/x", 0, Map.of("money:", 7.0), "bread", 1),
                new Edge("b/x", "b/x", 0, Map.of("bread", 1.0), "slice", 2),
                new Edge("r1", null, 0, Map.of("slice", 1.0), "toast", 1),
                new Edge("r2", null, 0, Map.of("bread", 1.0), "toast", 1),
                new Edge("/tienda", null, 0, Map.of("toast", 1.0), "money:", 9));
        ArbitrageAudit two = new ArbitrageAudit(() -> edges, Runnable::run, Runnable::run, () -> shop.settings, log);
        two.run(c -> assertEquals(1, c.size()));
        assertEquals(Set.of("b/x", "c/x"), two.disabled());
    }

    @Test
    void onlyTheLastRunCounts() {
        plant();
        shop.settings = Settings.economy("arbitrage: {on-cycle: disable}");
        List<Cycle> first = new ArrayList<>();
        audit.run(first::addAll);
        shop.put(TradeEdgesTest.buys("bread_in", "bread", 64, 1));
        audit.run(c -> { });
        Runnable old = async.poll();
        async.poll().run();
        old.run(); // la primera búsqueda termina después
        assertEquals(Set.of(), audit.disabled());
        assertEquals(1, first.size()); // quien la pidió recibe su respuesta
    }

    @Test
    void clearForgetsTheRunInProgress() {
        plant();
        shop.settings = Settings.economy("arbitrage: {on-cycle: disable}");
        run();
        audit.run(c -> { });
        audit.clear();
        async.poll().run();
        assertEquals(Set.of(), audit.disabled());
    }

    @Test
    void consoleWarningHasGainStepsAndLaps() {
        plant();
        audit.warn(run());
        String text = String.join("\n", logged);
        assertTrue(text.contains("+180 %"), text);
        assertTrue(text.contains("a/bread_out: 6 $ → 64 bread"), text);
        assertTrue(text.contains("b/bread_in: 64 bread → 16.8 $"), text);
        assertTrue(text.contains("7 veces"), text);
        logged.clear();
        audit.warn(List.of());
        assertEquals(List.of(), logged);
    }

    /** Si leer algo falla, se avisa y quien lo pidió no se queda esperando una excepción. */
    @Test
    void aFailureIsLogged() {
        ArbitrageAudit broken = new ArbitrageAudit(() -> {
            throw new IllegalStateException("x");
        }, Runnable::run, Runnable::run, () -> shop.settings, log);
        broken.run(c -> { });
        assertEquals(1, logged.size());
    }
}
