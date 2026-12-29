package com.sack.rpgroll.traders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.stall.StallSettings;
import com.sack.rpgroll.traders.model.SpawnType;
import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.Slot;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.trade.OfferState;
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
import net.kyori.adventure.key.Key;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.util.UUID;
import java.util.ArrayList;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Optional;
import java.util.stream.Collectors;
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

    /** De día, el gris y el negro no se leen sobre la placa del nombre. */
    @Test
    void namesCanBeReadOnTheirPlate() throws Exception {
        for (Path p : files("traders")) {
            String name = yaml(p).getString("display-name");
            assertTrue(name != null && !name.matches("&[078].*"), p.getFileName() + ": " + name);
        }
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
                Stream.concat(Stream.of(t.body()), t.biomeBodies().values().stream())
                        .filter(b -> b.kind() == BodyDef.Kind.MOBS)
                        .forEach(b -> assertTrue(bodies.contains(b.value()), t.id() + " " + b));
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
        Map<String, String> owners = Map.of("campo", "farmer", "mina", "cave_goblin", "cocina", "cook", "caza", "hunter");
        assertEquals(owners.keySet(), contracts.boards().keySet());
        owners.forEach((board, trader) -> assertEquals(board, shop.registry.trader(trader).orElseThrow().board()));
        Map<String, OwnItemDef> blocks = new HashMap<>();
        ownItems().values().stream().filter(d -> d.kind() == OwnKind.BOARD).forEach(d -> blocks.put(d.board(), d));
        assertEquals(owners.keySet(), blocks.keySet());
        assertTrue(blocks.values().stream().allMatch(d -> d.recipe() != null), blocks.toString());
        assertEquals("campo", new TraderParser().parse(yaml(RESOURCES.resolve("traders/_reference_full.yml"))).board());
        for (BoardDef board : contracts.boards().values()) {
            for (Slot slot : List.of(Slot.DAILY, Slot.WEEKLY, Slot.SPECIAL)) {
                assertTrue(of(contracts, board).anyMatch(c -> c.slot() == slot), board.id() + " " + slot);
            }
            assertTrue(of(contracts, board).anyMatch(ContractDef::delivery), board.id() + ": sin Quests no sale nada");
        }
    }

    private static Map<String, OwnItemDef> ownItems() throws Exception {
        return OwnItemSettings.parse(yaml(RESOURCES.resolve("items.yml")), m -> true, m -> true, p -> {
            throw new IllegalArgumentException(p);
        }).items();
    }

    private static List<TradeDef> all(Shop shop, String trader) {
        TraderDef t = shop.registry.trader(trader).orElseThrow();
        return Stream.concat(shop.registry.tradesOf(t).stream(), shop.registry.poolOf(t).stream()).toList();
    }

    /** El coleccionista solo viene con el silbato, y el silbato solo sale del trofeo. */
    @Test
    void theWhistleIsEarnedHunting() throws Exception {
        ItemRef whistle = ItemRef.parse("traders:silbato");
        Set<String> from = new HashSet<>();
        contracts().contracts().stream().filter(c -> c.reward().items().stream().anyMatch(i -> i.ref().equals(whistle)))
                .forEach(c -> from.add(c.template()));
        assertEquals(Set.of("trofeo"), from);
        assertTrue(new Shop().registry.trades().stream().noneMatch(t -> Stream.concat(t.costs().stream(), t.result().stream())
                .anyMatch(i -> i.ref().equals(whistle))));
        assertNull(ownItems().get("silbato").recipe());
        assertTrue(ownItems().values().stream().flatMap(d -> d.loot().stream()).noneMatch(l -> l.item().equals(whistle)));
    }

    @Test
    void thereAreTwentyAndTheStallKeeper() {
        Map<String, Long> kinds = new Shop().registry.traders().stream()
                .collect(Collectors.groupingBy(TraderDef::category, Collectors.counting()));
        assertEquals(Map.of("goblin", 3L, "oficio", 11L, "especial", 6L, "puesto", 1L), kinds);
    }

    @Test
    void eachSeasonShowsTwoOffers() {
        Shop shop = new Shop();
        TraderVisit vendor = new TraderVisit(shop.registry.trader("season_vendor").orElseThrow(), null);
        Customer who = new Customer(UUID.randomUUID(), 0, null);
        Set<String> seen = new HashSet<>();
        for (String season : List.of("spring", "summer", "autumn", "winter")) {
            shop.season = Optional.of(season);
            var offers = shop.engine(new FakeCurrency()).offers(who, vendor);
            assertEquals(2, offers.size(), season);
            offers.forEach(o -> assertTrue(seen.add(o.trade().id()), season + " repite " + o.trade().id()));
        }
        assertEquals(vendor.trader().tradeIds().size(), seen.size());
    }

    /** Las monedas del vacío y el silbato no se cambian por dinero, ni el vacío lo acepta. */
    @Test
    void theVoidDoesNotTouchMoney() {
        Shop shop = new Shop();
        Set<ItemRef> priceless = Set.of(ItemRef.parse("traders:moneda_vacio"), ItemRef.parse("traders:silbato"));
        for (TradeDef t : shop.registry.trades()) {
            assertTrue(t.price() == null || Stream.concat(t.costs().stream(), t.result().stream())
                    .noneMatch(i -> priceless.contains(i.ref())), t.id());
        }
        assertTrue(all(shop, "void_trader").stream().allMatch(t -> t.price() == null));
    }

    /** En una visita se juntan 42 monedas como mucho: la pluma pide dos y el orbe, tres. */
    @Test
    void theVoidRaritiesTakeSeveralVisits() {
        Shop shop = new Shop();
        ItemRef coin = ItemRef.parse("traders:moneda_vacio");
        int perVisit = all(shop, "void_trader").stream()
                .mapToInt(t -> t.maxUses() * t.result().stream().filter(r -> r.ref().equals(coin))
                        .mapToInt(r -> r.amount()).sum()).sum();
        assertEquals(42, perVisit);
        assertEquals(2, visits(shop, "void_trader_phoenix_feather", perVisit));
        assertEquals(3, visits(shop, "void_trader_ancient_orb", perVisit));
    }

    private static int visits(Shop shop, String trade, int perVisit) {
        return Math.ceilDiv(shop.registry.trade(trade).orElseThrow().costs().getFirst().amount(), perVisit);
    }

    /** Vender el sello cuesta amigos, y sigue abriendo el trato de los goblins. */
    @Test
    void sellingTheSealAngersTheGuild() {
        Shop shop = new Shop();
        ItemRef seal = ItemRef.parse("traders:sello_gremio");
        assertEquals(seal, shop.registry.trade("cave_goblin_scrap").orElseThrow().requires().item());
        List<TradeDef> buyers = shop.registry.trades().stream()
                .filter(t -> t.costs().stream().anyMatch(c -> c.ref().equals(seal))).toList();
        assertEquals(List.of("smuggler_seal"), buyers.stream().map(TradeDef::id).toList());
        assertEquals(Map.of("gremio_subterraneo", -10.0), buyers.getFirst().reputation());
        assertTrue(all(shop, "smuggler").stream().filter(t -> t.direction() == Direction.SELL_TO_PLAYER)
                .allMatch(t -> t.reputation().equals(Map.of("blacksmith", -2.0))));
    }

    /** Con solo Minecraft, la Lib y una economía: nada sale roto y nadie se queda sin nada que ofrecer. */
    @Test
    void withoutOtherPluginsNothingIsBroken() {
        Shop shop = new Shop(plugin -> false);
        assertTrue(new Shop().registry.trades().size() > shop.registry.trades().size());
        for (TraderDef trader : shop.registry.traders()) {
            if (trader.spawn().type() == SpawnType.PLAYER_RUN) {
                continue;
            }
            assertTrue(!all(shop, trader.id()).isEmpty(), trader.id());
            for (int day = 0; day < 20; day++) { // para que pase toda la rotación
                shop.engine(new FakeCurrency()).offers(new Customer(UUID.randomUUID(), 0, null), new TraderVisit(trader, null))
                        .forEach(o -> assertTrue(o.state() != OfferState.BROKEN, trader.id() + " " + o));
                shop.clock.advance(Duration.ofDays(1));
            }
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

    /** Una skin sin su PNG se vería morada y negra. */
    @Test
    void everySkinIsDrawn() throws Exception {
        Set<String> named = new HashSet<>();
        for (Path p : files("traders")) {
            TraderDef t = new TraderParser().parse(yaml(p));
            Stream.concat(Stream.of(t.body(), t.fallbackBody()), t.biomeBodies().values().stream())
                    .filter(b -> b.kind() == BodyDef.Kind.SKIN && !p.getFileName().toString().startsWith("_"))
                    .forEach(b -> named.add(b.value()));
        }
        assertTrue(named.contains("herrera"), named.toString());
        Set<String> written = new HashSet<>();
        for (Path p : files("models/skins")) {
            String name = p.getFileName().toString().replace(".yml", "");
            if (name.startsWith("_")) {
                continue;
            }
            written.add(name);
            Key texture = Key.key(yaml(p).getString("texture"));
            var image = ImageIO.read(RESOURCES.resolve("resourcepack/assets/" + texture.namespace() + "/textures/"
                    + texture.value() + ".png").toFile());
            assertEquals("64x64", image.getWidth() + "x" + image.getHeight(), name);
        }
        assertEquals(named, written);
    }

    /** En el catálogo se les distingue de un vistazo. El tendero de los puestos no sale en él. */
    @Test
    void everyTraderHasItsOwnIcon() throws Exception {
        Set<ItemRef> icons = new HashSet<>();
        for (Path p : files("traders")) {
            TraderDef t = new TraderParser().parse(yaml(p));
            if (!t.id().equals("player_stand")) {
                assertTrue(t.icon() != null, t.id());
                assertTrue(icons.add(t.icon()), t.id() + " repite " + t.icon());
            }
        }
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
                ItemRef.parse("traders:sello_gremio"), Set.of("autumn", "winter")), trade.requires());
        assertEquals("RPGRoll-Items", trade.plugin());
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

    /** Sin la licencia a la venta, sin receta del puesto o sin su comerciante, nadie podría poner uno. */
    @Test
    void aStallCanBeSetUpWithWhatTheJarBrings() throws Exception {
        StallSettings stalls = StallSettings.parse(yaml(RESOURCES.resolve("config.yml")).getConfigurationSection("stalls"));
        TraderDef keeper = new TraderParser().parse(yaml(RESOURCES.resolve("traders/" + stalls.trader() + ".yml")));
        assertEquals(SpawnType.PLAYER_RUN, keeper.spawn().type());
        Shop shop = new Shop();
        TradeDef license = shop.registry.tradesOf(shop.registry.trader("blacksmith").orElseThrow()).stream()
                .filter(t -> t.result().stream().anyMatch(r -> r.ref().equals(stalls.license()))).findFirst().orElseThrow();
        assertEquals("respected", license.requires().reputation());
        assertTrue(license.price().base() > 0);
        List<OwnItemDef> posts = OwnItemSettings.parse(yaml(RESOURCES.resolve("items.yml")), m -> true, m -> true, p -> { })
                .items().values().stream().filter(d -> d.kind() == OwnKind.POST).toList();
        assertEquals(List.of("puesto_comercial"), posts.stream().map(OwnItemDef::id).toList());
        assertNotNull(posts.getFirst().recipe());
        OwnItemDef chest = OwnItemSettings.parse(yaml(RESOURCES.resolve("items.yml")), m -> true, m -> true, p -> { }).items()
                .get("cofre_comercial");
        assertEquals(OwnKind.CHEST, chest.kind());
        assertNotNull(chest.recipe());
    }

    /** Un objeto propio mal escrito dejaría el intercambio roto, o un premio sin dar. */
    @Test
    void everyOwnItemNamedExists() throws Exception {
        Set<String> ids = yaml(RESOURCES.resolve("items.yml")).getConfigurationSection("items").getKeys(false);
        Set<String> named = new HashSet<>();
        List<Path> all = new ArrayList<>(List.of(RESOURCES.resolve("items.yml"), RESOURCES.resolve("contracts.yml")));
        all.addAll(files("traders"));
        all.addAll(files("trades"));
        for (Path p : all) {
            Matcher m = Pattern.compile("\"traders:([^\"<]+)\"").matcher(Files.readString(p));
            while (m.find()) {
                assertTrue(ids.contains(m.group(1)), p + " " + m.group());
                named.add(m.group(1));
            }
        }
        // Lo que no se fabrica tiene que salir de alguna parte.
        assertTrue(named.containsAll(Set.of("moneda_cobre", "moneda_plata", "moneda_oro", "sello_gremio", "cupon", "mapa",
                "bolsa")), named.toString());
    }

    /** El buscador de arbitraje no ve los sorteos: lo que sale de una bolsa no puede tener comprador. */
    @Test
    void nobodyBuysWhatABagGives() throws Exception {
        Set<ItemRef> prizes = new HashSet<>();
        OwnItemSettings.parse(yaml(RESOURCES.resolve("items.yml")), m -> true, m -> true, p -> { }).items().values()
                .forEach(d -> d.loot().forEach(l -> prizes.add(l.item())));
        assertEquals(3, prizes.size());
        Shop shop = new Shop();
        for (var trader : shop.registry.traders()) {
            for (TradeDef t : Stream.concat(shop.registry.tradesOf(trader).stream(), shop.registry.poolOf(trader).stream()).toList()) {
                assertTrue(t.costs().stream().noneMatch(c -> prizes.contains(c.ref())), t.id());
            }
        }
    }

    /** Valen siempre lo mismo: con el mejor trato, vendiendo miles y sin stock. */
    @Test
    void theCoinsHaveAFixedValue() {
        Shop shop = new Shop();
        var visit = new TraderVisit(shop.registry.trader("blacksmith").orElseThrow(), null);
        Map.of("cobre", 1.0, "plata", 10.0, "oro", 100.0).forEach((coin, value) -> {
            TradeDef trade = shop.registry.trade("blacksmith_coin_" + coin).orElseThrow();
            for (double discount : new double[]{-1, 0, 0.4}) {
                Customer who = new Customer(UUID.randomUUID(), discount, null);
                assertEquals(value, shop.pricing.price(visit, trade, who).orElseThrow(), coin);
            }
            shop.pricing.record(visit.trader(), trade, 5000);
            shop.clock.advance(Duration.ofHours(6));
            assertEquals(value, shop.pricing.price(visit, trade, new Customer(UUID.randomUUID(), 0, null)).orElseThrow(), coin);
        });
    }

    /** Menos quien atiende los puestos: pulsarlo abre la tienda de su dueño. */
    @Test
    void everyoneHasSomethingToSay() {
        new Shop().registry.traders().stream().filter(t -> t.spawn().type() != SpawnType.PLAYER_RUN)
                .forEach(t -> assertTrue(t.talk().size() >= 2, t.id()));
    }

    /** Un plato o un cultivo mal escrito no se podría completar nunca. */
    @Test
    void theCookingOfTheContractsExists() throws Exception {
        Path cooking = Path.of("../cooking/src/main/resources");
        Matcher m = Pattern.compile("(item|crop): \"rpgcooking:([^\"]+)\"").matcher(Files.readString(RESOURCES.resolve("contracts.yml")));
        int found = 0;
        for (; m.find(); found++) {
            Path file = cooking.resolve(m.group(1).equals("crop") ? "crops" : "foods").resolve(m.group(2) + ".yml");
            assertTrue(Files.exists(file), file.toString());
            assertFalse(Files.readString(file).contains("unlock"), file + ": lo podría pedir a quien no lo sabe hacer");
        }
        assertEquals(9, found);
    }
}
