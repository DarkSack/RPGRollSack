package com.sack.rpgroll.traders;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.price.Prices;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.traders.arbitrage.ArbitrageAudit;
import com.sack.rpgroll.traders.arbitrage.Edge;
import com.sack.rpgroll.traders.arbitrage.RecipeEdges;
import com.sack.rpgroll.traders.arbitrage.ServerShopEdges;
import com.sack.rpgroll.traders.arbitrage.TradeEdges;
import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.body.Bodies;
import com.sack.rpgroll.traders.body.Body;
import com.sack.rpgroll.traders.body.MobsBody;
import com.sack.rpgroll.traders.body.SkinBody;
import com.sack.rpgroll.traders.body.VillagerBody;
import com.sack.rpgroll.traders.command.TradersCommand;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractQuests;
import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.contract.ContractType;
import com.sack.rpgroll.traders.contract.QuestContracts;
import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.Currencies;
import com.sack.rpgroll.traders.currency.NoCurrency;
import com.sack.rpgroll.traders.gui.AdminMenu;
import com.sack.rpgroll.traders.gui.AdminTraderMenu;
import com.sack.rpgroll.traders.gui.BoardMenu;
import com.sack.rpgroll.traders.gui.CatalogMenu;
import com.sack.rpgroll.traders.gui.ContractsMenu;
import com.sack.rpgroll.traders.gui.HistoryMenu;
import com.sack.rpgroll.traders.gui.HubMenu;
import com.sack.rpgroll.traders.gui.ReputationMenu;
import com.sack.rpgroll.traders.gui.ShopDoor;
import com.sack.rpgroll.traders.gui.ShopMenu;
import com.sack.rpgroll.traders.gui.StallMenu;
import com.sack.rpgroll.traders.gui.TradersMenus;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.integration.DungeonClears;
import com.sack.rpgroll.traders.integration.DungeonLink;
import com.sack.rpgroll.traders.integration.Integrations;
import com.sack.rpgroll.traders.integration.Moments;
import com.sack.rpgroll.traders.integration.SeasonsLink;
import com.sack.rpgroll.traders.integration.StructuresLink;
import com.sack.rpgroll.traders.integration.TradersPlaceholders;
import com.sack.rpgroll.traders.item.CookingBridge;
import com.sack.rpgroll.traders.item.ExternalItems;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.item.ItemsAdderBridge;
import com.sack.rpgroll.traders.item.NexoBridge;
import com.sack.rpgroll.traders.item.OraxenBridge;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.item.VanillaVariants;
import com.sack.rpgroll.traders.listener.BlockListener;
import com.sack.rpgroll.traders.listener.ContractQuestListener;
import com.sack.rpgroll.traders.listener.CookingGoalListener;
import com.sack.rpgroll.traders.listener.CraftingGoalListener;
import com.sack.rpgroll.traders.listener.GoalListener;
import com.sack.rpgroll.traders.listener.MobsGoalListener;
import com.sack.rpgroll.traders.listener.OwnItemGuard;
import com.sack.rpgroll.traders.listener.OwnItemListener;
import com.sack.rpgroll.traders.listener.QuestReputationListener;
import com.sack.rpgroll.traders.listener.SessionListener;
import com.sack.rpgroll.traders.listener.SummonListener;
import com.sack.rpgroll.traders.listener.TraderBodyListener;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.DemandService;
import com.sack.rpgroll.traders.pricing.PriceSources;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.registry.ContentEditor;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.registry.EconomySettings;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.SpawnSettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.reputation.AscensionLink;
import com.sack.rpgroll.traders.reputation.FactionLink;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.spawn.BukkitSpawnWorld;
import com.sack.rpgroll.traders.spawn.Builds;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import com.sack.rpgroll.traders.stall.EconomyShops;
import com.sack.rpgroll.traders.stall.Shops;
import com.sack.rpgroll.traders.stall.StallChests;
import com.sack.rpgroll.traders.stall.StallService;
import com.sack.rpgroll.traders.stall.StallSettings;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.ContractState;
import com.sack.rpgroll.traders.storage.Database;
import com.sack.rpgroll.traders.storage.Dialect;
import com.sack.rpgroll.traders.storage.SqlTradeStore;
import com.sack.rpgroll.traders.trade.OfferSchedule;
import com.sack.rpgroll.traders.trade.Reconciler;
import com.sack.rpgroll.traders.trade.TradeEngine;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.logging.Level;

public final class TradersPlugin extends JavaPlugin {

    private static final long AUDIT_AFTER_EDIT = 600L; // 30 s

    private YamlLoader yaml;
    private LangManager lang;
    private Database database;
    private SqlTradeStore store;
    private StockService stock;
    private TraderRegistry registry;
    private PriceSources prices;
    private EconomySettings economy = EconomySettings.parse(new YamlConfiguration());
    private ReputationSettings reputation = ReputationSettings.bundled();
    private ContractSettings contracts = ContractSettings.parse(new YamlConfiguration(), problem -> { });
    private OwnItemSettings ownItems = new OwnItemSettings(Map.of());
    private OwnItems own;
    private StallSettings stallSettings = StallSettings.parse(null);
    private StallService stalls;
    private Shops shops = Shops.NONE;
    private Integrations integrations;
    private BlockListener blocks;
    private ArbitrageAudit audit;
    private TradeEngine engine;
    private TradeTransactionService transactions;
    private Bodies bodies;
    private TraderSpawnService spawns;
    private volatile CurrencyAdapter currency = new NoCurrency();
    private TradersServices services;
    private ReputationService standing;
    private ContractService contractors;
    private BukkitTask pendingAudit;
    private boolean menusServed; // SackResourcePack tiene los fondos del jar
    private boolean ready; // moneda elegida, un tick después de arrancar

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        ResourceCopier copier = new ResourceCopier(this);
        copier.copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true),
                new ResourceFile("spawn.yml", "spawn.yml", true),
                new ResourceFile("economy.yml", "economy.yml", true),
                new ResourceFile("reputation.yml", "reputation.yml", true),
                new ResourceFile("contracts.yml", "contracts.yml", true),
                new ResourceFile("items.yml", "items.yml", true),
                new ResourceFile("integrations.yml", "integrations.yml", true)));
        copier.copyDirectories(List.of("traders", "trades", "factions", "bodies", "models"));
        yaml = new YamlLoader(this);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        YamlConfiguration config = yaml.loadConfig("config.yml");
        integrations = new Integrations(yaml.loadConfig("integrations.yml"),
                getServer().getPluginManager()::isPluginEnabled, p -> getLogger().warning("✘ " + p));

        menusServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (menusServed) {
            getLogger().info("✔ Menús registrados en SackResourcePack (aplica con /srp publish).");
        }

        try {
            database = openDatabase(config.getConfigurationSection("storage"));
        } catch (SQLException | RuntimeException e) {
            getLogger().log(Level.SEVERE, "✘ No se pudo abrir la base de datos; RPGRoll-Traders se desactiva.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Clock clock = Clock.systemUTC();
        store = new SqlTradeStore(database, getLogger());
        stock = new StockService(store, clock, Duration.ofSeconds(Math.max(1, config.getInt("reserve-seconds", 15))),
                ZoneId.systemDefault());
        stock.load();

        own = new OwnItems(() -> ownItems, lang, id -> menusServed
                && getResource("resourcepack/assets/rpgroll_traders/items/" + id + ".json") != null);
        Things.give(this, OwnItems.TYPE, own::ids, own::create);
        VanillaVariants.all().forEach(v -> Things.register(this, v));
        externalItems();
        ItemFactory items = new ItemFactory();
        ItemCodec codec = new ItemCodec();
        ItemMatcher matcher = new ItemMatcher(items);
        QuoteBook quotes = new QuoteBook(clock, Duration.ofSeconds(Math.max(5, config.getInt("quote-ttl-seconds", 30))));
        registry = new TraderRegistry(this, yaml, integrations::on, getLogger());
        DemandService demand = new DemandService(store, clock, () -> economy);
        demand.load();
        prices = new PriceSources(demand);
        standing = new ReputationService(store, clock, ZoneId.systemDefault(), () -> reputation,
                registry, this::levelChanged);
        standing.load();
        Prices.register(this, (player, faction) -> faction == null ? 0
                : standing.factionDiscount(player.getUniqueId(), faction));
        OfferSchedule schedule = new OfferSchedule(registry, clock, ZoneId.systemDefault());
        Moments moments = Moments.of(integrations.on("RPGRoll-Seasons") ? SeasonsLink::season : at -> Optional.empty(),
                world -> spawns.events(world));
        PricingService pricing = new PricingService(() -> economy, registry, stock, schedule, prices,
                id -> currency.id(id), moments);
        audit = new ArbitrageAudit(() -> edges(pricing),
                task -> getServer().getScheduler().runTaskAsynchronously(this, task), task -> {
                    if (isEnabled()) { // el servidor se puede apagar con la búsqueda a medias
                        getServer().getScheduler().runTask(this, task);
                    }
                }, () -> economy, getLogger());
        BiPredicate<UUID, String> permitted = (id, permission) -> {
            Player player = getServer().getPlayer(id);
            return player != null && player.hasPermission(permission);
        };
        engine = new TradeEngine(schedule, pricing, stock, () -> currency, items, audit::disabled, standing,
                permitted, (id, item) -> {
                    Player player = getServer().getPlayer(id);
                    return player != null && new PlayerTradeInventory(player, matcher).count(item) > 0;
                }, (visit, at) -> spawns.attends(visit, at), moments, getLogger());
        transactions = new TradeTransactionService(store, stock, engine, pricing, standing, quotes, currency,
                items, codec, clock, Math.max(0, config.getDouble("quote-tolerance", 0.02)));
        int closed = new Reconciler(store, transactions.mailbox(), clock).reconcile();
        if (closed > 0) {
            getLogger().warning("• " + closed + " intercambio(s) a medias del último apagado: cerrados (lo cobrado"
                    + " y no entregado está en el buzón de cada jugador).");
        }

        contractors = new ContractService(store, clock, ZoneId.systemDefault(), () -> contracts, standing, permitted,
                transactions.exchange(), items, () -> currency,
                id -> new PlayerTradeInventory(getServer().getPlayer(id), matcher), this::contractClosed);
        contractors.cooking(integrations.on("RPGRoll-Cooking"));
        contractors.load();

        SpawnSettings settings = spawnSettings();
        bodies = createBodies();
        spawns = new TraderSpawnService(registry, store, stock, new BukkitSpawnWorld(bodies, lang, standing,
                (at, radius) -> blocks.camp(at, radius), moments, builds(clock)), settings,
                clock, new Random(), getLogger());
        reload();

        PlacedBlocks placed = new PlacedBlocks();
        stalls = new StallService(() -> stallSettings, () -> shops, store, registry, spawns, placed,
                (player, item) -> new PlayerTradeInventory(player, matcher).count(item) > 0, getServer()::getWorld);

        if (integrations.on("RPGRoll-Quests")) {
            linkQuests(getServer().getPluginManager().getPlugin("RPGRoll-Quests"));
        }

        if (integrations.on("PlaceholderAPI")) {
            new TradersPlaceholders(getPluginMeta().getVersion(), standing, contractors).register();
        }

        if (integrations.on("RPGRoll-Dungeons")) {
            DungeonLink dungeons = DungeonLink.of(getServer().getPluginManager().getPlugin("RPGRoll-Dungeons"), spawns,
                    registry, getLogger());
            getServer().getScheduler().runTaskTimer(this, dungeons::tick, 20L, 20L);
        }

        ChatPromptManager prompts = new ChatPromptManager(this, lang);
        getServer().getPluginManager().registerEvents(prompts, this);
        services = new TradersServices(registry, engine, schedule, pricing, demand, stock, quotes,
                transactions, transactions.mailbox(), matcher, items, codec, lang, store, () -> currency, spawns, audit,
                standing, contractors, own, stalls, new ContentEditor(getDataFolder().toPath(), this::contentEdited),
                prompts, task -> getServer().getScheduler().runTask(this, task));

        // Economy y Vault registran sus servicios en su propio onEnable: se elige la moneda un tick después.
        getServer().getScheduler().runTask(this, () -> {
            currency = Currencies.select(getServer().getPluginManager());
            transactions.currency(currency);
            prices.market(Currencies.market(currency, getLogger()::warning));
            getLogger().info("Moneda: " + currency.name() + ".");
            if (integrations.on("RPGRoll-Ascension")) {
                standing.link(FactionLink.orNone(() -> AscensionLink.of(
                        getServer().getPluginManager().getPlugin("RPGRoll-Ascension")), getLogger()::warning));
            }
            if (registry.pluginsChanged()) {
                registry.reload(); // alguno que pide un intercambio arrancó después que Traders
            }
            warnLinks();
            ready = true;
            auditArbitrage(); // aquí y no antes: ya están la moneda, la tienda y las recetas de los demás

            // También un tick después: los cuerpos usan otros plugins y los mundos ya tienen que estar cargados.
            spawns.load();
            getServer().getScheduler().runTaskTimer(this, spawns::tick, 20L, 20L);
            if (getServer().getPluginManager().isPluginEnabled("RPGRoll-Economy")) {
                shops = EconomyShops.open();
            }
            stalls.load();
            getServer().getScheduler().runTaskTimer(this, stalls::tick, 1L, 20L);
            restock(new StallChests(stalls, () -> stallSettings.maxStock(), placed, getServer()::getWorld));
            long every = settings.checkEvery().toSeconds() * 20;
            getServer().getScheduler().runTaskTimer(this, spawns::naturalPass, every, every);

            getServer().getOnlinePlayers().forEach(p -> contractors.joined(p.getUniqueId())); // tras un /reload
            getServer().getScheduler().runTaskTimer(this, contractors::tick, 1200L, 1200L);
        });

        // Con la base caída, reconectar y guardar lo pendiente aunque nadie comercie.
        getServer().getScheduler().runTaskTimer(this, store::available, 600L, 600L);

        getServer().getPluginManager().registerEvents(new SessionListener(this, services), this);
        ShopDoor door = new ShopDoor(standing, lang, (player, visit) -> new ShopMenu(player, services, visit, 0).open());
        getServer().getPluginManager().registerEvents(new TraderBodyListener(spawns,
                (player, visit) -> stalls.ofInstance(visit.instance()).ifPresentOrElse(
                        stall -> StallMenu.enter(player, services, stall), () -> door.enter(player, visit)), clock), this);
        getServer().getPluginManager().registerEvents(
                new SummonListener(spawns, registry, matcher, door::refuses, lang, clock), this);
        blocks = new BlockListener(services, placed, stalls);
        getServer().getPluginManager().registerEvents(blocks, this);
        getServer().getPluginManager().registerEvents(new OwnItemGuard(), this);
        getServer().getPluginManager().registerEvents(new OwnItemListener(services, new Random()), this);
        Things.summon(this, "comerciante", () -> registry.traders().stream().map(TraderDef::id).toList(),
                (id, at) -> registry.trader(id).flatMap(t -> spawns.summon(t, at)).isPresent());
        TradersCommand command = new TradersCommand(services, this::reload, new TradersCommand.Menus() {
            @Override
            public void shop(Player player, TraderDef trader) {
                door.enter(player, new TraderVisit(trader, null));
            }

            @Override
            public void hub(Player player) {
                new HubMenu(player, services).open();
            }

            @Override
            public void reputation(Player player) {
                new ReputationMenu(player, services, 0).open();
            }

            @Override
            public void contracts(Player player) {
                new ContractsMenu(player, services, null, null).open();
            }

            @Override
            public void board(Player player, BoardDef board) {
                new BoardMenu(player, services, board, null).open();
            }

            @Override
            public void history(Player player) {
                history(player, player.getUniqueId());
            }

            @Override
            public void history(Player player, UUID of) {
                new HistoryMenu(player, services, of).open();
            }

            @Override
            public void catalog(Player player) {
                new CatalogMenu(player, services, 0).open();
            }

            @Override
            public void admin(Player player) {
                new AdminMenu(player, services, 0).open();
            }

            @Override
            public void edit(Player player, String trader) {
                new AdminTraderMenu(player, services, trader).open();
            }
        }, name -> getServer().getPlayerExact(name), name -> {
                    OfflinePlayer known = getServer().getOfflinePlayerIfCached(name);
                    return known == null ? null : known.getUniqueId();
                },
                () -> getServer().getOnlinePlayers().stream().map(Player::getName).toList(),
                () -> getServer().getWorlds().stream().map(World::getName).toList());
        BrigadierCommands.register(this, "rpgtraders", "Comerciantes de RPGRoll", List.of(), command, command,
                "rpgtraders.use");

        getLogger().info("✔ RPGRoll-Traders habilitado. " + registry.traders().size() + " comerciante(s).");
    }

    /** Las construcciones de RPGRoll-Structures que atraen comerciantes. */
    private Builds builds(Clock clock) {
        if (integrations.on("RPGRoll-Structures")) {
            try {
                return StructuresLink.register(clock);
            } catch (IllegalStateException e) {
                getLogger().warning("✘ RPGRoll-Structures: " + e.getMessage() + ". Sus construcciones no atraerán"
                        + " comerciantes hasta reiniciar el servidor.");
            }
        }
        return Builds.NONE;
    }

    /** Los ítems de ItemsAdder, Oraxen y Nexo, para cobrar, dar y {@code /dar}. */
    private void externalItems() {
        List<ExternalItems> found = new ArrayList<>();
        if (integrations.on("ItemsAdder")) {
            found.add(ItemsAdderBridge.open());
        }
        if (integrations.on("Oraxen")) {
            found.add(OraxenBridge.open());
        }
        if (integrations.on("Nexo")) {
            found.add(NexoBridge.open());
        }
        found.forEach(e -> Things.register(this, e));
        if (integrations.on("RPGRoll-Cooking")) {
            found.add(CookingBridge.open()); // sin registrarlo, que ya lo hace Cooking
        }
        ExternalItems.install(found);
    }

    private void levelChanged(ReputationService.Change change) {
        Player player = getServer().getPlayer(change.player());
        if (player != null) {
            lang.send(player, change.to().from() > change.from().from() ? "reputation.level_up" : "reputation.level_down",
                    "target", services.name(change.target()), "level", change.to().name());
        }
    }

    /** Las misiones dan reputación y cuentan el progreso de los contratos, y Traders les avisa de lo que no ven. */
    private void linkQuests(Plugin quests) {
        getServer().getPluginManager().registerEvents(new QuestReputationListener(standing), this);
        ContractQuests link = ContractQuests.orNone(() -> {
            ContractQuests q = QuestContracts.of(quests);
            q.publish(contracts.contracts());
            return q;
        }, getLogger()::warning);
        if (!link.available()) {
            return;
        }
        contractors.link(link);
        getServer().getPluginManager().registerEvents(new ContractQuestListener(contractors), this);
        GoalListener.Progress progress = QuestContracts.progress(quests);
        getServer().getPluginManager().registerEvents(new GoalListener(progress), this);
        if (integrations.on("RPGRoll-Crafting")) {
            getServer().getPluginManager().registerEvents(new CraftingGoalListener(progress), this);
        }
        if (integrations.on("RPGRoll-Cooking")) {
            getServer().getPluginManager().registerEvents(new CookingGoalListener(progress), this);
        }
        if (integrations.on("RPGRoll-Mobs")) {
            getServer().getPluginManager().registerEvents(new MobsGoalListener(progress), this);
        }
        if (integrations.on("RPGRoll-Dungeons")) {
            DungeonClears clears = DungeonLink.clears(getServer().getPluginManager().getPlugin("RPGRoll-Dungeons"), progress);
            getServer().getScheduler().runTaskTimer(this, () -> clears.tick(getServer().getOnlinePlayers()), 20L, 20L);
        }
        transactions.onTraded((id, trader, times) -> {
            Player player = getServer().getPlayer(id);
            if (player != null) {
                progress.add(player, "TRADE_WITH", Map.of("trader", trader), times);
            }
        });
    }

    private void contractClosed(ContractService.Notice notice) {
        Player player = getServer().getPlayer(notice.row().player());
        if (player == null) {
            return;
        }
        OwnItems.takePapers(player.getInventory(), notice.row().contract());
        ContractState state = notice.row().state();
        lang.send(player, "contract.closed." + state.name().toLowerCase(Locale.ROOT), "contract",
                notice.contract() == null ? notice.row().contract() : notice.contract().name());
        if (notice.mailed()) {
            lang.send(player, "contract.mailed");
        }
    }

    /** Los modelos, antes de que FreeMinecraftModels (que se habilita en STARTUP) lea su carpeta. */
    @Override
    public void onLoad() {
        new ResourceCopier(this).copyDirectories(List.of("models"));
        if (getServer().getPluginManager().getPlugin("RPGRoll-Mobs") == null) {
            return;
        }
        try {
            MobsBody.syncModels(new File(getDataFolder(), "models").toPath(), getDataFolder().toPath().getParent());
        } catch (IOException | LinkageError e) {
            getLogger().log(Level.WARNING, "✘ No se pudieron copiar los modelos a FreeMinecraftModels", e);
        }
    }

    private Bodies createBodies() {
        Map<BodyDef.Kind, Body> kinds = new EnumMap<>(BodyDef.Kind.class);
        kinds.put(BodyDef.Kind.VILLAGER, new VillagerBody());
        kinds.put(BodyDef.Kind.WANDERING, VillagerBody.WANDERING);
        kinds.put(BodyDef.Kind.SKIN, new SkinBody(new File(getDataFolder(), "models/skins").toPath(), () -> menusServed,
                getLogger()));
        if (integrations.on("RPGRoll-Mobs")) {
            kinds.put(BodyDef.Kind.MOBS, MobsBody.create(getServer().getPluginManager().getPlugin("RPGRoll-Mobs"),
                    new File(getDataFolder(), "bodies").toPath(), getLogger()));
        }
        return new Bodies(kinds, getLogger());
    }

    /** Un spawn.yml roto no tumba el plugin: se usan los valores de fábrica y se avisa. */
    private SpawnSettings spawnSettings() {
        try {
            return SpawnSettings.parse(yaml.loadConfig("spawn.yml"));
        } catch (IllegalArgumentException e) {
            getLogger().warning("✘ " + e.getMessage() + ": se usan los valores de fábrica.");
            return SpawnSettings.parse(new YamlConfiguration());
        }
    }

    /** Con economy.yml roto siguen los valores que ya había (al arrancar, los de fábrica). */
    private EconomySettings economySettings() {
        try {
            return EconomySettings.parse(yaml.loadConfig("economy.yml"));
        } catch (IllegalArgumentException e) {
            getLogger().warning("✘ " + e.getMessage() + ": se quedan los valores anteriores.");
            return economy;
        }
    }

    /** Con reputation.yml roto siguen los valores que ya había (al arrancar, los de fábrica). */
    private ReputationSettings reputationSettings() {
        try {
            return ReputationSettings.parse(yaml.loadConfig("reputation.yml"));
        } catch (IllegalArgumentException e) {
            getLogger().warning("✘ " + e.getMessage() + ": se quedan los valores anteriores.");
            return reputation;
        }
    }

    /** Se programa cada vez: chest-every puede cambiar con /rpgtraders reload. */
    private void restock(StallChests chests) {
        getServer().getScheduler().runTaskLater(this, () -> {
            restock(chests);
            chests.tick();
        }, Math.max(1, stallSettings.chestEvery().toMillis() / 50));
    }

    /** Con stalls mal escrito siguen los valores que ya había (al arrancar, los de fábrica). */
    private StallSettings stallSettings(YamlConfiguration config) {
        try {
            return StallSettings.parse(config.getConfigurationSection("stalls"));
        } catch (IllegalArgumentException e) {
            getLogger().warning("✘ " + e.getMessage() + ": se quedan los valores anteriores.");
            return stallSettings;
        }
    }

    /** Con un ajuste general de contracts.yml roto siguen los tableros que ya había (al arrancar, ninguno). */
    private ContractSettings contractSettings() {
        try {
            return ContractSettings.parse(yaml.loadConfig("contracts.yml"), p -> getLogger().warning("✘ " + p));
        } catch (IllegalArgumentException e) {
            getLogger().warning("✘ " + e.getMessage() + ": se quedan los valores anteriores.");
            return contracts;
        }
    }

    /** Registro, idioma, precios, reputación y aparición. Base de datos, presupuestos y reservas se leen solo al arrancar. */
    private void reload() {
        YamlConfiguration config = yaml.loadConfig("config.yml");
        lang.reload(config.getString("language", "es"));
        TradersMenus.register(config.getString("menus.pack", "auto"), menusServed);
        economy = economySettings();
        reputation = reputationSettings();
        contracts = contractSettings();
        contractors.publish();
        stallSettings = stallSettings(config);
        ownItems = OwnItemSettings.parse(yaml.loadConfig("items.yml"), Material::isItem, Material::isBlock,
                p -> getLogger().warning("✘ " + p));
        own.recipes(getServer());
        loadTraders();
        if (ready) {
            warnLinks();
            auditArbitrage();
        }
    }

    /** Comerciantes, intercambios, facciones y cuerpos. */
    private void loadTraders() {
        registry.reload();
        registry.reputationProblems(reputation).forEach(p -> getLogger().warning("✘ " + p));
        registry.contractProblems(contracts, reputation).forEach(p -> getLogger().warning("✘ " + p));
        engine.forgetWarnings();
        bodies.reload();
        spawns.reload(spawnSettings());
    }

    /** Tras cada cambio en el editor. La búsqueda de arbitraje es lo caro: una sola, cuando se deja de tocar. */
    private void contentEdited() {
        loadTraders();
        if (pendingAudit != null) {
            pendingAudit.cancel();
        }
        pendingAudit = getServer().getScheduler().runTaskLater(this, this::auditArbitrage, AUDIT_AFTER_EDIT);
    }

    private void warnLinks() {
        if (!integrations.on("RPGRoll-Dungeons")
                && contracts.contracts().stream().anyMatch(c -> c.type() == ContractType.DUNGEON)) {
            getLogger().warning("✘ contracts.yml tiene encargos DUNGEON, pero RPGRoll-Dungeons no está o está apagado en"
                    + " integrations.yml: no se podrán completar.");
        }
        standing.linkProblems().forEach(p -> getLogger().warning("✘ " + p));
    }

    /** Sin búsqueda automática, un intercambio cortado a mano vuelve con el reload. */
    private void auditArbitrage() {
        if (economy.auditOnStart()) {
            audit.run(audit::warn);
        } else {
            audit.clear();
        }
    }

    /** Todo lo que convierte unas cosas en otras: intercambios, recetas y la tienda de Economy. */
    private List<Edge> edges(PricingService pricing) {
        List<Edge> all = new ArrayList<>(TradeEdges.of(registry, pricing, currency));
        all.addAll(RecipeEdges.read(getServer().recipeIterator(),
                getServer().getServicesManager().getRegistrations(RecipeSource.class).stream()
                        .map(RegisteredServiceProvider::getProvider).toList(), getLogger()::warning));
        Plugin shops = getServer().getPluginManager().getPlugin("RPGRoll-Economy");
        if (shops != null && shops.isEnabled()) {
            all.addAll(ServerShopEdges.read(shops, currency::id));
        }
        return all;
    }

    private Database openDatabase(ConfigurationSection storage) throws SQLException {
        String type = storage == null ? "sqlite" : storage.getString("type", "sqlite").toLowerCase(Locale.ROOT);
        if (type.equals("mysql") || type.equals("mariadb")) {
            String url = Database.mysqlUrl(storage.getString("mysql.host", "localhost"),
                    storage.getInt("mysql.port", 3306), storage.getString("mysql.database", "rpgrolltraders"));
            return Database.open(Dialect.MYSQL, url, storage.getString("mysql.user", "root"),
                    storage.getString("mysql.password", ""), getLogger());
        }
        String file = storage == null ? "data.db" : storage.getString("sqlite.file", "data.db");
        getDataFolder().mkdirs();
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + new File(getDataFolder(), file).getAbsolutePath(), "",
                "", getLogger());
    }

    @Override
    public void onDisable() {
        if (spawns != null) {
            spawns.shutdown();
        }
        if (stock != null) {
            stock.releaseAll();
        }
        if (store != null) {
            store.flush();
        }
        if (database != null) {
            database.close();
        }
    }
}
