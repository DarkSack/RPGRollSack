package com.sack.rpgroll.cooking;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.chef.ChefCooks;
import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.chef.ChefService;
import com.sack.rpgroll.cooking.chef.ChefStore;
import com.sack.rpgroll.cooking.chef.SqlChefStore;
import com.sack.rpgroll.cooking.chef.Unlocks;
import com.sack.rpgroll.cooking.command.CookingCommand;
import com.sack.rpgroll.cooking.contest.ContestNews;
import com.sack.rpgroll.cooking.contest.ContestService;
import com.sack.rpgroll.cooking.contest.SqlContestStore;
import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.crop.CropDisplays;
import com.sack.rpgroll.cooking.crop.CropListener;
import com.sack.rpgroll.cooking.crop.CropRepository;
import com.sack.rpgroll.cooking.crop.CropService;
import com.sack.rpgroll.cooking.crop.CropSkin;
import com.sack.rpgroll.cooking.crop.Greenhouses;
import com.sack.rpgroll.cooking.crop.SeedChests;
import com.sack.rpgroll.cooking.crop.StateSkin;
import com.sack.rpgroll.cooking.crop.WorldGround;
import com.sack.rpgroll.cooking.event.CropHarvestedEvent;
import com.sack.rpgroll.cooking.event.DishCookedEvent;
import com.sack.rpgroll.cooking.gui.AmountMenu;
import com.sack.rpgroll.cooking.gui.BookListener;
import com.sack.rpgroll.cooking.gui.CardMenu;
import com.sack.rpgroll.cooking.gui.ChainMenu;
import com.sack.rpgroll.cooking.gui.ContestMenu;
import com.sack.rpgroll.cooking.gui.CookingMenu;
import com.sack.rpgroll.cooking.gui.CookingMenus;
import com.sack.rpgroll.cooking.gui.CookingServices;
import com.sack.rpgroll.cooking.gui.GreenhouseMenu;
import com.sack.rpgroll.cooking.gui.KitchenMenu;
import com.sack.rpgroll.cooking.gui.NutritionMenu;
import com.sack.rpgroll.cooking.gui.PickMenu;
import com.sack.rpgroll.cooking.gui.PlantMenu;
import com.sack.rpgroll.cooking.gui.RecipeMenu;
import com.sack.rpgroll.cooking.gui.RestaurantMenu;
import com.sack.rpgroll.cooking.gui.StationMenu;
import com.sack.rpgroll.cooking.gui.Stations;
import com.sack.rpgroll.cooking.integration.CookingCrops;
import com.sack.rpgroll.cooking.integration.CookingRecipeSource;
import com.sack.rpgroll.cooking.integration.SeasonsBridge;
import com.sack.rpgroll.cooking.item.Bags;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.CraftRecipes;
import com.sack.rpgroll.cooking.item.ExternalItems;
import com.sack.rpgroll.cooking.item.Feast;
import com.sack.rpgroll.cooking.item.Feasts;
import com.sack.rpgroll.cooking.item.Freshness;
import com.sack.rpgroll.cooking.item.FreshnessListener;
import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.item.Look;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.item.VanillaFoods;
import com.sack.rpgroll.cooking.item.VanillaGuard;
import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.nutrition.EffectsBridge;
import com.sack.rpgroll.cooking.nutrition.ExtrasNeeds;
import com.sack.rpgroll.cooking.nutrition.NutrientTable;
import com.sack.rpgroll.cooking.nutrition.NutritionListener;
import com.sack.rpgroll.cooking.nutrition.NutritionService;
import com.sack.rpgroll.cooking.nutrition.PlayerBody;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.GainCheck;
import com.sack.rpgroll.cooking.registry.Problem;
import com.sack.rpgroll.cooking.restaurant.Money;
import com.sack.rpgroll.cooking.restaurant.RestaurantNews;
import com.sack.rpgroll.cooking.restaurant.RestaurantRules;
import com.sack.rpgroll.cooking.restaurant.RestaurantService;
import com.sack.rpgroll.cooking.restaurant.SqlRestaurantStore;
import com.sack.rpgroll.cooking.served.Meal;
import com.sack.rpgroll.cooking.served.ServedDisplays;
import com.sack.rpgroll.cooking.served.ServedListener;
import com.sack.rpgroll.cooking.served.ServedRules;
import com.sack.rpgroll.cooking.served.ServedService;
import com.sack.rpgroll.cooking.station.Chain;
import com.sack.rpgroll.cooking.station.ChainService;
import com.sack.rpgroll.cooking.station.HeatSource;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.KitchenHolder;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationCodec;
import com.sack.rpgroll.cooking.station.StationDisplays;
import com.sack.rpgroll.cooking.station.StationListener;
import com.sack.rpgroll.cooking.station.StationRepository;
import com.sack.rpgroll.cooking.station.StationService;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.common.block.ItemContainers;
import com.sack.rpgroll.common.crop.CropAdapter;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.cooking.api.CookingAPI;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.storage.Database;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** RPGRoll-Cooking: cocina por pasos. Aquí solo se arranca, se recarga y se cierra. */
public final class CookingPlugin extends JavaPlugin implements Listener {

    private static final List<String> CONTENT = List.of("ingredients", "foods", "utensils", "stations", "recipes", "crops");

    private final KitchenHolder kitchen = new KitchenHolder();
    private final ServerRecipes table = new ServerRecipes(() -> kitchen.get().items());
    private final CraftRecipes crafts = new CraftRecipes(table);
    private final VanillaFoods vanillaFoods = new VanillaFoods(table);
    private boolean hardFoods;
    private LangManager lang;
    private String language = "es";
    private boolean packServed;
    private StationService stations;
    private CropService crops;
    private String cropLook = "auto";
    private CropService.Settings farming;
    private NutritionService nutrition;
    private ServedRules served;
    private ChefRules progression;
    private RestaurantService restaurants;
    private RestaurantRules restaurantRules;
    private Map<Integer, List<String>> rewards = Map.of();
    private Database database;
    private ChefService chefs;
    private Freshness.Rules preservation;
    private final Map<String, Double> prices = new HashMap<>();
    private final Map<String, Boolean> servedModels = new HashMap<>();
    private boolean started;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN) || !LibVersion.atLeast(this, "1.1.22")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ResourceCopier copier = new ResourceCopier(this);
        copier.copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true),
                new ResourceFile("nutrition.yml", "nutrition.yml", true), new ResourceFile("effects.yml", "effects.yml", true),
                new ResourceFile("progression.yml", "progression.yml", true), new ResourceFile("challenges.yml", "challenges.yml", true)));
        copier.copyDirectories(CONTENT);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        packServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (packServed) {
            getLogger().info("✔ Ítems, estaciones y menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        load();
        chefs = new ChefService(openChefs(), () -> new Unlocks(kitchen.get().content(), progression), this::onMain, chefNews());
        ChefCooks cooks = new ChefCooks(() -> kitchen.get(), chefs, (player, dish) -> {
            NutritionService.View view = nutrition == null ? null : nutrition.view(player);
            return view != null && view.profile().tried.contains(dish);
        }, ThreadLocalRandom.current(), (by, recipe, made, edible) ->
                new DishCookedEvent(by, recipe.id(), made, Qualities.of(made).ordinal(), edible).callEvent());

        Bags bags = new Bags(items -> ItemStack.serializeItemsAsBytes(items.stream().map(i -> i == null ? ItemStack.empty() : i).toList()),
                bytes -> Arrays.stream(ItemStack.deserializeItemsFromBytes(bytes)).map(i -> i.isEmpty() ? null : i)
                        .collect(Collectors.toList()));
        StationRepository repository = new StationRepository(new StationCodec<>(bags.write(), bags.read()));
        stations = new StationService(kitchen, repository, new StationDisplays(this::look, this::partLook, this::servedLook), Protection::canBreak,
                cooks);
        stations.containers(ItemContainers::find);
        ChainService chains = new ChainService(stations, repository, cooks, (chain, end) -> tellChain(chain, end));
        restaurants = new RestaurantService(new SqlRestaurantStore(database), stations, Money.VAULT, () -> restaurantRules, System::currentTimeMillis,
                this::onMain, new RestaurantNews(lang, this::dishName));
        ContestService contests = new ContestService(new SqlContestStore(database), () -> kitchen.get(), () -> rewards, System::currentTimeMillis, this::onMain,
                new ContestNews(lang, this::dishName));
        StationListener.PlaceCheck canPlace = (player, block, item) -> Protection.canPlace(player, List.of(block), item);
        CropSkin skin = states() ? new StateSkin() : new CropDisplays(look -> cropLook("crop/", look));
        // Sin at(), que retiraría lo que ya no está: se pregunta desde el barrido de las plantas.
        Function<Block, StationKind> stationAt = block -> repository.get(block).filter(s -> !s.locked() && block.getType() == StationService.CARRIER)
                .map(s -> s.state().kind()).orElse(null);
        Greenhouses greenhouses = new Greenhouses(() -> repository.loaded().stream().map(Station::block)
                .filter(block -> stationAt.apply(block) == StationKind.GREENHOUSE).toList(), block -> WorldGround.cell(block, b -> stationAt.apply(b) != null), Bukkit::getCurrentTick);
        boolean seasons = getServer().getPluginManager().isPluginEnabled("RPGRoll-Seasons");
        WorldGround ground = new WorldGround(stationAt, greenhouses::covers,
                block -> seasons ? SeasonsBridge.at(block.getLocation()).orElse(null) : null);
        crops = new CropService(kitchen, new CropRepository(), skin, ground, Protection::canBreak, canPlace,
                WorldGround::grow, ThreadLocalRandom.current(), () -> farming, cooks::harvest);
        crops.onHarvest((player, spot, items) -> new CropHarvestedEvent(player, spot.block(), spot.crop().id(), items).callEvent());
        CookingServices services = new CookingServices(stations, crops, cooks, look -> cropLook("crop/icon/", look), () -> nutrition,
                () -> served.enabled(), lang,
                () -> language, this::reload, bags, chains, restaurants, contests, greenhouses);

        Things.give(this, ItemRef.OWN, () -> kitchen.get().content().items().stream().map(CookItem::id).toList(),
                id -> kitchen.get().items().fresh(ItemRef.own(id), 1));
        RecipeSource.register(this, new CookingRecipeSource(services));
        CropAdapter.register(this, new CookingCrops(crops));
        CookingAPI.init(kitchen, cooks::automated);
        CookingCommand command = new CookingCommand(services, getServer()::getPlayerExact,
                () -> getServer().getOnlinePlayers().stream().map(Player::getName).toList());
        BrigadierCommands.register(this, "rpgcooking", "Cocina de RPGRoll", List.of(), command, command, "rpgcooking.use");

        Predicate<Block> opens = block -> block.getType().isInteractable()
                && !(block.getBlockData() instanceof Campfire); // la olla se pone encima sin agacharse
        getServer().getPluginManager().registerEvents(new VanillaGuard(), this);
        getServer().getPluginManager().registerEvents(new FreshnessListener(item -> kitchen.get().items().left(item), lang), this);
        getServer().getPluginManager().registerEvents(new SeedChests(kitchen, ThreadLocalRandom.current()), this);
        getServer().getPluginManager().registerEvents(new BookListener(services, opens), this);
        getServer().getPluginManager().registerEvents(this, this);

        // Un tick después ya están los ítems de los demás módulos: una estación que cargara antes devolvería los pedidos
        // de una receta que los usa, porque para ella aún no existiría.
        getServer().getScheduler().runTask(this, () -> {
            load().forEach(p -> getLogger().warning("• " + p.where() + ": " + lang.raw("problem." + p.key(), numbered(p))
                    .replaceAll("&[0-9a-f]", "")));
            getServer().getPluginManager().registerEvents(new StationListener(stations, lang,
                    (player, station) -> Stations.open(player, services, station),
                    canPlace, opens, block -> crops.at(block).isPresent()), this);
            getServer().getPluginManager().registerEvents(new CropListener(crops, lang,
                    (player, block) -> new PlantMenu(player, services, block).open(), opens), this);
            Predicate<Block> notATable = block -> opens.test(block) || stations.at(block).filter(s -> s.locked() || !s.state().kind().surface()).isPresent()
                    || crops.at(block).isPresent();
            ServedService dishes = new ServedService(new ServedDisplays(this::servedLook, ItemStack::serializeAsBytes, ItemStack::deserializeBytes),
                    () -> served, Meal::of, canPlace::allows, Protection::canBreak,
                    (player, item) -> new PlayerItemConsumeEvent(player, item, EquipmentSlot.HAND).callEvent(), portions(), lang,
                    Bukkit::getCurrentTick);
            getServer().getPluginManager().registerEvents(new ServedListener(dishes, notATable,
                    task -> getServer().getScheduler().runTask(this, task)), this);
            stations.onRemoved(station -> getServer().getScheduler().runTask(this, () -> dishes.check(station.block()))); // lo servido encima cae
            nutrition = new NutritionService(kitchen, new PlayerBody(), extras(),
                    getServer().getPluginManager().isPluginEnabled("RPGRoll-Effects") ? (player, id) -> EffectsBridge.apply(player, id) : null,
                    lang, () -> language);
            getServer().getPluginManager().registerEvents(new NutritionListener(nutrition), this);
            getServer().getOnlinePlayers().forEach(player -> {
                nutrition.join(player);
                chefs.join(player.getUniqueId());
            });
            getServer().getScheduler().runTaskTimer(this, chefs::tick, ChefService.PERIOD, ChefService.PERIOD);
            started = true;
            getServer().getScheduler().runTaskTimer(this, nutrition::tick, NutritionService.PERIOD, NutritionService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, stations::tick, StationService.PERIOD, StationService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, chains::tick, ChainService.PERIOD, ChainService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, restaurants::tick, RestaurantService.PERIOD, RestaurantService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, contests::tick, ContestService.PERIOD, ContestService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, crops::tick, 1, 1);
            for (World world : getServer().getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    stations.load(chunk);
                    crops.load(chunk);
                    if (chunk.isEntitiesLoaded()) {
                        stations.entitiesLoaded(chunk, List.of(chunk.getEntities()));
                        dishes.load(List.of(chunk.getEntities()));
                    }
                }
            }
            getServer().getScheduler().runTaskTimer(this, this::refreshMenus, 20, 20);
            getLogger().info("✔ RPGRoll-Cooking: " + kitchen.get().content().items().size() + " ítems, "
                    + kitchen.get().content().recipes().size() + " recetas y "
                    + kitchen.get().content().crops().size() + " cultivos.");
        });
    }

    /** Primero el plugin: ExtrasNeeds importa sus clases. */
    private NutritionService.Needs extras() {
        return getServer().getPluginManager().isPluginEnabled("RPGRoll-Extras") && ExtrasNeeds.available() ? new ExtrasNeeds() : null;
    }

    private static Object[] numbered(Problem p) {
        Object[] out = new Object[p.args().size() * 2];
        for (int i = 0; i < p.args().size(); i++) {
            out[i * 2] = i;
            out[i * 2 + 1] = p.args().get(i);
        }
        return out;
    }

    /** Lee la configuración y el contenido, y pone al día las recetas de la mesa. */
    private List<Problem> load() {
        Path folder = getDataFolder().toPath();
        YamlConfiguration config = YamlConfiguration.loadConfiguration(folder.resolve("config.yml").toFile());
        language = config.getString("language", "es");
        lang.reload(language);
        cropLook = config.getString("crops.look", "auto").toLowerCase(Locale.ROOT);
        int perChunk = Math.clamp(config.getInt("crops.per-chunk", 256), 1, 4096);
        farming = new CropService.Settings((int) (Math.clamp(config.getDouble("crops.offline-hours", 2), 0, 240) * 72_000),
                states() ? perChunk : Math.min(perChunk, CropDisplays.MAX_PER_CHUNK),
                new CropService.Advanced(config.getBoolean("crops.advanced.planters", true), config.getBoolean("crops.advanced.trellises", true),
                        config.getBoolean("crops.advanced.greenhouse", true), config.getBoolean("crops.advanced.crosses", false),
                        config.getBoolean("crops.advanced.seasons", false)));
        served = ServedRules.read(config);
        preservation = Freshness.Rules.read(config);
        restaurantRules = RestaurantRules.read(config);
        rewards = ContestNews.rewards(config);
        prices.clear();
        ConfigurationSection priced = config.getConfigurationSection("prices");
        if (priced != null) {
            priced.getKeys(false).forEach(id -> prices.put(id, priced.getDouble(id)));
        }
        progression = ChefRules.read(YamlConfiguration.loadConfiguration(folder.resolve("progression.yml").toFile()));
        CookingMenus.register(config.getString("menus.pack", "auto"), packServed);
        hardFoods = VanillaFoods.hard(config.getString("vanilla-foods", "keep"));
        List<GainCheck.Edge> edges = new ArrayList<>(ServerRecipes.edges());
        if (hardFoods) {
            edges.addAll(VanillaFoods.edges());
        }
        List<Problem> problems = kitchen.load(ContentRegistry.load(folder, ExternalItems::exists, edges),
                this::build, started);
        registerCrafts();
        return problems;
    }

    private Kitchen build(ContentRegistry content) {
        Effort effort = new Effort(content);
        CookingItems items = new CookingItems(content, effort, language, packServed, ExternalItems::create,
                quality -> lang.component("quality.line", "quality", quality, "stars", "★".repeat(quality.ordinal())), prices);
        Freshness fresh = new Freshness(content, preservation, () -> (int) (getServer().getWorlds().getFirst().getFullTime() / 24_000), lang);
        Set<ItemRef> foreign = content.recipes().stream().flatMap(r -> CookPlan.costs(r).stream())
                .flatMap(p -> p.options().stream()).filter(ref -> !ref.isOwn() && !ref.type().equals(ItemRef.VANILLA))
                .collect(Collectors.toSet());
        return new Kitchen(content, effort, new NutrientTable(content, effort), new ItemMatcher(foreign, ExternalItems::create, fresh::spoiled),
                items(items, fresh),
                HeatSource.load(content.heat())::at,
                HeatSource.fuel(content.fuel(), this::tag));
    }

    private static Kitchen.Items items(CookingItems items, Freshness fresh) {
        return new Kitchen.Items() {
            @Override
            public Optional<ItemStack> create(ItemRef ref, int amount) {
                return items.create(ref, amount);
            }

            @Override
            public Optional<ItemStack> fresh(ItemRef ref, int amount) {
                return items.create(ref, amount).map(fresh::stamp);
            }

            @Override
            public ItemStack graded(ItemStack item, Quality quality) {
                return items.graded(item, quality);
            }

            @Override
            public ItemStack chilled(ItemStack item) {
                return fresh.chilled(item);
            }

            @Override
            public OptionalInt left(ItemStack item) {
                return fresh.left(item);
            }
        };
    }

    private Collection<Material> tag(String name) {
        NamespacedKey key = NamespacedKey.fromString(name);
        Tag<Material> tag = key == null ? null : Bukkit.getTag(Tag.REGISTRY_ITEMS, key, Material.class);
        if (tag == null) {
            getLogger().warning("stations/_fuel.yml: no existe la lista de ítems «" + name + "».");
            return List.of();
        }
        return tag.getValues();
    }

    /** Quien tenga un menú abierto vería recetas que ya no son: se cierran, menos el que pidió la recarga desde el suyo. */
    private List<Problem> reload() {
        List<Problem> problems = load();
        nutrition.reload();
        closeMenus(StationMenu.class);
        closeMenus(AmountMenu.class);
        closeMenus(ChainMenu.class);
        closeMenus(PickMenu.class);
        return problems;
    }

    private void registerCrafts() {
        crafts.register(kitchen.get().content().crafts().stream()
                .filter(shape -> shape.keys().values().stream().allMatch(ref -> kitchen.get().items().create(ref, 1).isPresent()))
                .toList());
        vanillaFoods.apply(hardFoods);
        Bukkit.updateRecipes();
        getServer().getOnlinePlayers().forEach(this::teach);
    }

    /** {@code /minecraft:reload} borra las recetas de los plugins. */
    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent e) {
        vanillaFoods.serverReloaded();
        registerCrafts();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        teach(e.getPlayer());
        chefs.join(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        chefs.quit(e.getPlayer().getUniqueId());
    }

    /** Sin base de datos se cocina igual, pero nadie sube de nivel hasta que se arregle y se reinicie. */
    private ChefStore openChefs() {
        try {
            ConfigurationSection storage = YamlConfiguration.loadConfiguration(getDataFolder().toPath().resolve("config.yml").toFile())
                    .getConfigurationSection("storage");
            database = Database.open("RPGRoll-Cooking", getDataFolder().toPath(), storage, getClassLoader(), CookingSchema.STEPS, getLogger());
            return new SqlChefStore(database);
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "No se pudo abrir la base de datos de los cocineros: revisa «storage» en config.yml.", e);
            return new ChefStore() {
                @Override
                public CompletableFuture<Chef> load(UUID player) {
                    return CompletableFuture.failedFuture(e);
                }

                @Override
                public CompletableFuture<Void> save(UUID player, Chef chef) {
                    return CompletableFuture.failedFuture(e);
                }
            };
        }
    }

    /** Al hilo del servidor. Apagándose ya no hace falta: lo pendiente va directo a la base. */
    private void onMain(Runnable task) {
        if (isEnabled()) {
            getServer().getScheduler().runTask(this, task);
        }
    }

    private ChefService.Listener chefNews() {
        return new ChefService.Listener() {
            @Override
            public void leveled(UUID player, int level) {
                tell(player, "chef.leveled", "level", level);
            }

            @Override
            public void mastered(UUID player, String dish, int rank) {
                tell(player, "chef.mastered", "dish", dishName(dish), "rank", rank);
            }

            @Override
            public void challenged(UUID player, Challenge challenge) {
                tell(player, "chef.challenged", "challenge", challenge.name(language));
            }

            private void tell(UUID id, String key, Object... args) {
                Player player = getServer().getPlayer(id);
                if (player != null) {
                    lang.send(player, key, args);
                    player.playSound(player, "minecraft:entity.player.levelup", 0.6f, 1.4f);
                }
            }
        };
    }

    private String dishName(String id) {
        return kitchen.get().content().item(id).map(i -> i.name(language)).orElse(id);
    }

    private void tellChain(Chain<ItemStack> chain, ChainService.End end) {
        Player player = getServer().getPlayer(chain.by());
        if (player != null) {
            lang.send(player, end == ChainService.End.DONE ? "chain.done" : "chain.broken", "dish", kitchen.get().content().recipe(chain.recipe())
                    .map(r -> dishName(r.output().id())).orElse(chain.recipe()));
        }
    }

    private void teach(Player player) {
        player.discoverRecipes(crafts.keys());
        player.discoverRecipes(vanillaFoods.keys());
    }

    /** Nexo, ItemsAdder y Oraxen también dibujan sobre el hilo: con los dos, se verían mezclados. */
    private boolean states() {
        return switch (cropLook) {
            case "states" -> true;
            case "displays" -> false;
            default -> packServed && Stream.of("Nexo", "ItemsAdder", "Oraxen").noneMatch(getServer().getPluginManager()::isPluginEnabled);
        };
    }

    /** Una etapa como ítem; sin el paquete, la semilla o la cosecha. */
    private ItemStack cropLook(String folder, String look) {
        if (packServed) {
            return modelled(ItemStack.of(Material.WHEAT_SEEDS), folder + look);
        }
        boolean ripe = look.endsWith("_ripe") || look.contains("_" + Crop.RIPE);
        return kitchen.get().content().crop(look.replaceFirst("(_\\d|_young|_fruit|_ripe)(_top)?$", "")).flatMap(c -> kitchen.get().items().create(ripe ? c.item() : c.seed(), 1))
                .orElseGet(() -> ItemStack.of(Material.WHEAT_SEEDS));
    }

    /** El modelo de una estación; sin el paquete, el bloque vanilla que se le parece. */
    private ItemStack look(String station, boolean lit) {
        ItemStack item = kitchen.get().items().create(ItemRef.own(station), 1).orElseGet(() -> ItemStack.of(Material.BARREL));
        return packServed ? modelled(item, "station/" + station + (lit ? "_on" : "")) : item;
    }

    /** La pieza que se mueve; sin el paquete no hay ninguna que se le parezca. */
    private ItemStack partLook(String station) {
        return packServed ? modelled(ItemStack.of(Material.BARREL), "station/" + station + "_part") : null;
    }

    private ServedService.Portions portions() {
        return new ServedService.Portions() {
            @Override
            public Optional<Feast> of(ItemStack item) {
                return Feasts.of(item);
            }

            @Override
            public ItemStack with(ItemStack item, Feast feast) {
                return Feasts.with(item, feast, lang.component("served.portions", "left", feast.left(), "total", feast.portions()));
            }

            @Override
            public ItemStack shared(ItemStack item) {
                return Feasts.shared(item);
            }
        };
    }

    /** Un plato servido. Uno añadido en los YAML no trae modelo 3D: su icono, tumbado. */
    private Look servedLook(ItemStack item) {
        String id = item.getType() == Material.BOWL ? "bowl" : item.getType() == Material.GLASS_BOTTLE ? "bottle" : CookingItems.id(item).orElse("") + Feasts.of(item).map(f -> f.stage().suffix).orElse("");
        boolean solid = packServed && servedModels.computeIfAbsent(id,
                i -> getResource("resourcepack/assets/" + CookingItems.NAMESPACE + "/items/served/" + i + ".json") != null);
        return new Look(solid ? modelled(ItemStack.of(Material.BOWL), "served/" + id) : item, solid);
    }

    private static ItemStack modelled(ItemStack item, String model) {
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(CookingItems.NAMESPACE, model));
        item.setItemMeta(meta);
        return item;
    }

    private void refreshMenus() {
        for (Player player : getServer().getOnlinePlayers()) {
            switch (GUIListener.getActiveGUI(player)) {
                case RecipeMenu menu -> menu.tick();
                case KitchenMenu menu -> menu.tick();
                case ChainMenu menu -> menu.tick();
                case CardMenu menu -> menu.tick();
                case RestaurantMenu menu -> menu.tick();
                case ContestMenu menu -> menu.tick();
                case PlantMenu menu -> menu.tick();
                case GreenhouseMenu menu -> menu.tick();
                case NutritionMenu menu -> menu.tick();
                case null, default -> { }
            }
        }
    }

    private void closeMenus(Class<? extends InventoryGUI> type) {
        for (Player player : getServer().getOnlinePlayers()) {
            if (type.isInstance(GUIListener.getActiveGUI(player))) {
                player.closeInventory();
            }
        }
    }

    @Override
    public void onDisable() {
        if (!started) {
            return;
        }
        // Los menús primero: sus iconos son ítems de verdad, y sin el plugin nadie cancela los clics.
        step(() -> closeMenus(CookingMenu.class));
        step(restaurants::close); // antes que las estaciones: puede devolver un plato a su despensa
        step(nutrition::close);
        step(stations::close);
        step(chefs::close);
        step(() -> {
            if (database != null) {
                database.close();
            }
        });
        step(crops::close);
        step(crafts::unregister);
        step(vanillaFoods::close);
    }

    private void step(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Al apagar", e);
        }
    }
}
