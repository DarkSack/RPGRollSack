package com.sack.rpgroll.traders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.Slot;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.registry.FactionParser;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.TradeParser;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Todo el contenido de fábrica carga, también los _reference_full, y las referencias existen. */
class BundledContentTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static List<Path> files(String folder) throws Exception {
        try (Stream<Path> walk = Files.list(RESOURCES.resolve(folder))) {
            return walk.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    private static YamlConfiguration yaml(Path file) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(Files.readString(file));
        return c;
    }

    /** Los ids de Shop son los de fábrica: que sus pruebas (y la de arbitraje) miren todo lo que se instala. */
    @Test
    void theTestShopHasEverything() throws Exception {
        Shop shop = new Shop();
        Set<String> expected = new HashSet<>();
        for (String folder : List.of("traders", "trades")) {
            for (Path p : files(folder)) {
                String name = p.getFileName().toString().replace(".yml", "");
                if (!name.startsWith("_")) {
                    expected.add(name);
                }
            }
        }
        Set<String> loaded = new HashSet<>();
        shop.registry.traders().forEach(t -> {
            loaded.add(t.id());
            shop.registry.tradesOf(t).forEach(x -> loaded.add(x.id()));
            shop.registry.poolOf(t).forEach(x -> loaded.add(x.id()));
        });
        assertEquals(expected, loaded);
    }

    @Test
    void theFarmerBuysCropsAndSellsBread() {
        Shop shop = new Shop();
        var farmer = shop.registry.trader("farmer").orElseThrow();
        assertEquals(3, shop.schedule.trades(farmer).size()); // el trigo y dos de la rotación
        assertEquals(List.of("farmer_bread"), shop.registry.poolOf(farmer).stream()
                .filter(t -> t.direction() == Direction.SELL_TO_PLAYER).map(TradeDef::id).toList());
    }

    /** La misma versión en los dos sitios. */
    @Test
    void versionMatches() throws Exception {
        String version = yaml(RESOURCES.resolve("plugin.yml")).getString("version");
        assertTrue(Files.readString(Path.of("build.gradle.kts")).contains("version = \"" + version + "\""), version);
    }

    @Test
    void everyFileParsesAndReferencesExist() throws Exception {
        Set<String> bodies = new HashSet<>();
        for (Path p : files("bodies")) {
            MobDefinition body = new MobParser().parse(yaml(p));
            if (!p.getFileName().toString().startsWith("_")) {
                bodies.add(body.id());
                String model = body.model().modelEngineId();
                assertTrue(Files.isRegularFile(RESOURCES.resolve("models/" + model + ".bbmodel")), model);
            }
        }
        Set<String> trades = new HashSet<>();
        for (Path p : files("trades")) {
            String id = new TradeParser().parse(yaml(p)).id();
            if (!p.getFileName().toString().startsWith("_")) {
                trades.add(id);
            }
        }
        List<Path> traders = files("traders");
        assertTrue(traders.size() >= 4);
        for (Path p : traders) {
            var t = new TraderParser().parse(yaml(p));
            if (!p.getFileName().toString().startsWith("_")) {
                assertEquals(p.getFileName().toString(), t.id() + ".yml");
                if (t.body().kind() == BodyDef.Kind.MOBS) {
                    assertTrue(bodies.contains(t.body().value()), t.id() + " " + t.body());
                }
                assertTrue(trades.containsAll(t.tradeIds()), t.id() + " " + t.tradeIds());
                if (t.rotation() != null) {
                    assertTrue(trades.containsAll(t.rotation().pool()), t.id() + " " + t.rotation());
                }
            }
        }
    }

    /** Un nivel, una facción o un comerciante mal escrito bloquearía el intercambio para todos. */
    @Test
    void reputationReferencesExist() throws Exception {
        Shop shop = new Shop();
        assertEquals(List.of(), shop.registry.reputationProblems(ReputationSettings.bundled()));
        Set<String> factions = new HashSet<>();
        for (Path p : files("factions")) {
            String id = new FactionParser().parse(yaml(p)).id();
            if (!p.getFileName().toString().startsWith("_")) {
                assertEquals(p.getFileName().toString(), id + ".yml");
                factions.add(id);
            }
        }
        assertEquals(Set.of("gremio_subterraneo"), factions);
        for (Path p : files("traders")) {
            String faction = new TraderParser().parse(yaml(p)).faction();
            assertTrue(faction == null || factions.contains(faction), p + " " + faction);
        }
    }

    private static ContractSettings contracts() throws Exception {
        return ContractSettings.parse(yaml(RESOURCES.resolve("contracts.yml")), problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    @Test
    void theBoardsLoadAndTheirTradersExist() throws Exception {
        ContractSettings contracts = contracts();
        Shop shop = new Shop();
        assertEquals(List.of(), shop.registry.contractProblems(contracts, ReputationSettings.bundled()));
        assertEquals(Set.of("campo", "mina"), contracts.boards().keySet());
        assertEquals("campo", shop.registry.trader("farmer").orElseThrow().board());
        assertEquals("mina", shop.registry.trader("cave_goblin").orElseThrow().board());
        assertEquals("campo", new TraderParser().parse(yaml(RESOURCES.resolve("traders/_reference_full.yml"))).board());
        for (BoardDef board : contracts.boards().values()) {
            for (Slot slot : List.of(Slot.DAILY, Slot.WEEKLY, Slot.SPECIAL)) {
                assertTrue(of(contracts, board).anyMatch(c -> c.slot() == slot), board.id() + " " + slot);
            }
            assertTrue(of(contracts, board).anyMatch(ContractDef::delivery), board.id() + ": sin Quests no sale nada");
        }
    }

    private static Stream<ContractDef> of(ContractSettings contracts, BoardDef board) {
        return contracts.contracts().stream().filter(c -> board.templates().contains(c.template()));
    }

    /** Si no, el tablero sería la forma de vender, y el comerciante sobraría. */
    @Test
    void aDeliveryPaysAtMostTwiceWhatSellingTheSamePays() throws Exception {
        ContractSettings contracts = contracts();
        Shop shop = new Shop();
        int compared = 0;
        for (var trader : shop.registry.traders()) {
            BoardDef board = trader.board() == null ? null : contracts.boards().get(trader.board());
            if (board == null) {
                continue;
            }
            for (ContractDef c : of(contracts, board).filter(ContractDef::delivery).toList()) {
                for (TradeDef t : Stream.concat(shop.registry.tradesOf(trader).stream(),
                        shop.registry.poolOf(trader).stream()).toList()) {
                    if (t.direction() == Direction.BUY_FROM_PLAYER && t.price() != null
                            && t.costs().getFirst().ref().equals(c.goal().item())) {
                        double sold = t.price().base() / t.costs().getFirst().amount() * c.goal().amount();
                        assertTrue(c.reward().money() <= 2 * sold, c.id() + " paga " + c.reward().money() + " y vender, " + sold);
                        compared++;
                    }
                }
            }
        }
        assertTrue(compared >= 3, "solo se compararon " + compared);
    }

    @Test
    void theGoblinKeepsItsGemsForAcquaintances() {
        TradeDef gems = new Shop().registry.trade("cave_goblin_gems").orElseThrow();
        assertEquals("neutral", gems.requires().reputation());
        assertEquals(1, gems.maxUses());
    }

    /** El ejemplo de cada clave nueva tiene que leerse como se explica. */
    @Test
    void theReferencesShowReputation() throws Exception {
        TradeDef trade = new TradeParser().parse(yaml(RESOURCES.resolve("trades/_reference_full.yml")));
        assertEquals(new Requirement("neutral", "known", "mi.permiso",
                ItemRef.parse("traders:sello_gremio")), trade.requires());
        assertEquals(Map.of("blacksmith", -2.0), trade.reputation());
        assertEquals(new SpawnConditions.FactionNeed("gremio_subterraneo", "known"), new TraderParser()
                .parse(yaml(RESOURCES.resolve("traders/_reference_full.yml"))).spawn().conditions().factionNeed());
    }

    /** Sin su dibujo, un objeto propio se vería como el material del que está hecho. */
    @Test
    void everyOwnItemIsDrawn() throws Exception {
        Set<String> ids = new HashSet<>(yaml(RESOURCES.resolve("items.yml")).getConfigurationSection("items").getKeys(false));
        ids.add(OwnItems.CONTRACT_ID);
        Path pack = RESOURCES.resolve("resourcepack/assets/rpgroll_traders");
        for (String id : ids) {
            assertTrue(Files.exists(pack.resolve("items/" + id + ".json")), id);
            assertTrue(Files.exists(pack.resolve("models/" + id + ".json")), id);
            assertTrue(Files.exists(pack.resolve("textures/item/" + id + ".png")), id);
        }
    }
}
