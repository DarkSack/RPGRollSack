package com.sack.rpgroll.utilities;

import com.sack.rpgroll.utilities.order.OrderAdmin;
import com.sack.rpgroll.utilities.store.TrashLog;
import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.gui.TrashMenu;
import com.sack.rpgroll.utilities.chest.BukkitChestWorld;
import com.sack.rpgroll.utilities.chest.ChestListener;
import com.sack.rpgroll.utilities.chest.ChestRepository;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.device.Absorbed;
import com.sack.rpgroll.utilities.gui.CrossingMenu;
import com.sack.rpgroll.utilities.gui.DetectorMenu;
import com.sack.rpgroll.utilities.gui.ReceiverMenu;
import com.sack.rpgroll.utilities.recipe.Brewing;
import com.sack.rpgroll.utilities.recipe.PotionKeys;
import com.sack.rpgroll.utilities.machine.SorterType;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.recipe.VanillaCrafting;
import com.sack.rpgroll.utilities.machine.CraftWork;
import com.sack.rpgroll.utilities.machine.DisenchantWork;
import com.sack.rpgroll.utilities.machine.EnchantWork;
import com.sack.rpgroll.utilities.machine.Gear;
import com.sack.rpgroll.utilities.machine.RepairWork;
import com.sack.rpgroll.utilities.machine.ItemMachineType;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.recipe.RecipeStation;
import com.sack.rpgroll.utilities.command.RpguAdminCommands;
import com.sack.rpgroll.utilities.command.RpguCommand;
import com.sack.rpgroll.utilities.debug.DebugBufferType;
import com.sack.rpgroll.utilities.debug.DebugChestType;
import com.sack.rpgroll.utilities.storage.Backups;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.api.MenuSection;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.BlockRegistry;
import com.sack.rpgroll.utilities.block.JarResources;
import com.sack.rpgroll.utilities.block.StockFiles;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkMarkers;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceDisplays;
import com.sack.rpgroll.utilities.device.DeviceGuardListener;
import com.sack.rpgroll.utilities.device.DeviceGuardListener.ExplosionPolicy;
import com.sack.rpgroll.utilities.device.DeviceListener;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.device.PlacementRules;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.journal.Journal;
import com.sack.rpgroll.utilities.scheduler.DegradeLevel;
import com.sack.rpgroll.utilities.scheduler.Flusher;
import com.sack.rpgroll.utilities.scheduler.UtilitiesScheduler;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.CableDisplays;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.pipe.ChestPermit;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.pipe.EndWork;
import com.sack.rpgroll.utilities.pipe.FlowMeter;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.ChestArms;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.ConduitType;
import com.sack.rpgroll.utilities.pipe.FluidRoutes;
import com.sack.rpgroll.utilities.pipe.PipeFx;
import com.sack.rpgroll.utilities.pipe.PipeRoutes;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.pipe.PipeType;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import com.sack.rpgroll.utilities.index.ChunkLoads;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.FarRepository;
import com.sack.rpgroll.utilities.index.GameNames;
import com.sack.rpgroll.utilities.index.IndexerListener;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.command.Players;
import com.sack.rpgroll.utilities.index.Deposit;
import com.sack.rpgroll.utilities.index.NetCounts;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.WirelessItem;
import com.sack.rpgroll.utilities.index.WirelessReach;
import com.sack.rpgroll.utilities.store.Fronted;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.store.RangeType;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.gui.IndexerMenu;
import com.sack.rpgroll.utilities.gui.IndexerMenus;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Asks;
import com.sack.rpgroll.utilities.gui.ProcessorMenu;
import com.sack.rpgroll.utilities.gui.OrderGui;
import com.sack.rpgroll.utilities.gui.DrawerMenu;
import com.sack.rpgroll.utilities.store.BukkitFronts;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.ChestUpgrade;
import com.sack.rpgroll.utilities.store.Compacting;
import com.sack.rpgroll.utilities.disk.DiskGuard;
import com.sack.rpgroll.utilities.disk.DiskItems;
import com.sack.rpgroll.utilities.disk.DiskRepository;
import com.sack.rpgroll.utilities.disk.DiskRescue;
import com.sack.rpgroll.utilities.disk.DiskStore;
import com.sack.rpgroll.utilities.disk.DriveClicks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.gui.DriveMenu;
import com.sack.rpgroll.utilities.gui.FilterMenu;
import com.sack.rpgroll.utilities.store.ControllerType;
import com.sack.rpgroll.utilities.store.DrawerClicks;
import com.sack.rpgroll.utilities.store.DrawerFronts;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.DrawerWall;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.StoreContainers;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.store.VanillaCompacting;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.pipe.SignalType;
import com.sack.rpgroll.utilities.pipe.Signals;
import com.sack.rpgroll.utilities.pipe.SwitchType;
import com.sack.rpgroll.utilities.pipe.ValveType;
import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.energy.CableType;
import com.sack.rpgroll.utilities.energy.generator.FuelGenerator;
import com.sack.rpgroll.utilities.energy.generator.CombustionGenerator;
import com.sack.rpgroll.utilities.energy.generator.LavaGenerator;
import com.sack.rpgroll.utilities.energy.generator.SolarPanel;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.EnergyService;
import com.sack.rpgroll.utilities.energy.EnergyMigrations;
import com.sack.rpgroll.utilities.energy.charge.ChargingStation;
import com.sack.rpgroll.utilities.energy.charge.ItemEnergyRepository;
import com.sack.rpgroll.utilities.energy.charge.PortableBattery;
import com.sack.rpgroll.utilities.api.ChargeableItems;
import com.sack.rpgroll.utilities.fluid.FluidPusher;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.fluid.OneTankType;
import com.sack.rpgroll.utilities.fluid.PumpType;
import com.sack.rpgroll.utilities.fluid.PumpWorld;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.materials.VanillaGuardListener;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipeLoader;
import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilitiesRecipeSource;
import com.sack.rpgroll.utilities.recipe.VanillaSmelting;
import com.sack.rpgroll.utilities.recipe.VanillaStonecutting;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.api.UtilitiesStorage;
import com.sack.rpgroll.utilities.storage.SqlWork;
import com.sack.rpgroll.utilities.storage.ModuleMigrations;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.gui.AdminDevicesMenu;
import com.sack.rpgroll.utilities.gui.DeviceGui;
import com.sack.rpgroll.utilities.gui.EndMenu;
import com.sack.rpgroll.utilities.gui.NetMenu;
import com.sack.rpgroll.utilities.gui.ChestMenu;
import com.sack.rpgroll.utilities.gui.DeviceMenu;
import com.sack.rpgroll.utilities.gui.FluidDeviceMenu;
import com.sack.rpgroll.utilities.gui.Emptying;
import com.sack.rpgroll.utilities.gui.FluidIcons;
import com.sack.rpgroll.utilities.gui.MachineMenu;
import com.sack.rpgroll.utilities.machine.ItemPusher;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.multiblock.BukkitGhost;
import com.sack.rpgroll.utilities.multiblock.Ghost;
import com.sack.rpgroll.utilities.multiblock.Multiblocks;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.gui.RecipeViewerMenu;
import com.sack.rpgroll.utilities.gui.MonitorMenu;
import com.sack.rpgroll.utilities.gui.PeopleMenu;
import com.sack.rpgroll.utilities.gui.SearchDialog;
import com.sack.rpgroll.utilities.gui.TextDialog;
import com.sack.rpgroll.utilities.gui.TableMenu;
import com.sack.rpgroll.utilities.gui.ValveMenu;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.world.BukkitFrontWorld;
import com.sack.rpgroll.utilities.world.BukkitZoneWorld;
import com.sack.rpgroll.utilities.world.DetectorType;
import com.sack.rpgroll.utilities.world.Feeder;
import com.sack.rpgroll.utilities.world.FisherWork;
import com.sack.rpgroll.utilities.world.ItemCollector;
import com.sack.rpgroll.utilities.world.MinerWork;
import com.sack.rpgroll.utilities.world.OrbCollector;
import com.sack.rpgroll.utilities.world.PlacerWork;
import com.sack.rpgroll.utilities.world.UserWork;
import com.sack.rpgroll.utilities.world.ZoneType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** RPGRoll-Utilities: dispositivos y utilidades. */
public class UtilitiesPlugin extends JavaPlugin implements Listener {

    private LangManager lang;
    private Expansions expansions;
    /** Crea el tipo de una máquina de una expansión. */
    private java.util.function.BiFunction<MachineSpec, Supplier<BlockLook>, DeviceType> machineTypes;
    private FluidIcons fluidIcons;
    private final Crafting.Cached crafting = new Crafting.Cached(Crafting.BUKKIT);
    /** Crea el tipo de un bloque de {@code blocks/}. */
    private java.util.function.BiFunction<BlockDef, Supplier<BlockLook>, DeviceType> blockTypes;
    private BlockRegistry blocks;
    /** Los bloques cuyos cambios de la última recarga esperan al reinicio. */
    private List<String> restartPending = List.of();
    /** Si el pack del jar quedó registrado en SackResourcePack (para {@code menus.pack: auto}). */
    private boolean embeddedPack;
    private MainQueue main;
    private Database database;
    private UtilitiesRegistry registry;
    private UtilitiesItems items;
    private final ChunkIndex index = new ChunkIndex();
    private TrustRepository trust;
    private Journal journal;
    private Flusher flusher;
    private UtilitiesScheduler scheduler;
    private ChestStore chests;
    private EndWork ends;
    private ItemPusher pusher;
    /** Añade un ítem de una expansión a las recetas, a /rpgu give y a /dar. */
    private java.util.function.BiConsumer<String, Supplier<ItemStack>> newItem;
    private boolean pipeFx;
    /** Lo que leen por tick entre todos los menús de indexador abiertos. */
    private static final long INDEXER_NANOS = 2_000_000;
    /** Lo mismo, entre todos los monitores. */
    private static final long MONITOR_NANOS = 500_000;
    private NetCounts counts;
    private int indexerMax;
    private Orders orders;
    private TerminalAccess terminalRights;
    private Orders.Rules orderRules = new Orders.Rules(true, ORDER_CRAFTS, ORDER_ENERGY);
    private Asks.Limits orderLimits = new Asks.Limits(ORDER_STEPS, ORDER_MS * 1_000_000L);
    private int orderMost = ORDER_MOST;
    /** Los días que se guarda un disco perdido. */
    private int keepLost = 30;
    private NetChests netChests;
    private DrawerWall wall;
    private TrashLog trashLog;
    private PlayerSaves saves;
    /** El tamaño de cada tipo de disco. */
    private final Map<String, Long> diskBytes = new java.util.HashMap<>();
    private DiskItems diskItems;
    private final Set<String> wirelessTypes = new java.util.HashSet<>();
    private WirelessItem wireless;
    private DiskStore disks;
    private final Compacting compacting = new Compacting(this::compactingPairs, Stacks.BUKKIT);
    private StoreContainers stores; // null con una Lib anterior a la 1.1.19
    private final DrawerFronts fronts = new DrawerFronts(new BukkitFronts(() -> java.util.Locale.forLanguageTag(locale().replace('_', '-'))),
            () -> Bukkit.getOnlinePlayers().stream().map(p -> BlockPos.of(p.getLocation().getBlock())).toList());
    /** Null si no se pudo leer qué cofres ve cada indexador: hasta reiniciar, solo se ven los cargados. */
    private FarChests farChests;
    private FarFetch farFetch;
    /** Si ya aparecieron los dispositivos de un chunk. */
    private java.util.function.Predicate<com.sack.rpgroll.utilities.device.ChunkKey> activeChunks;
    private GameNames gameNames;
    private DeviceGuardListener guard;
    private DeviceListener deviceListener;
    private DeviceService devices;
    private static final int TRANSPORT_PLAYER = 300;
    private static final int STORAGE_PLAYER = 500;
    private static final int STORAGE_CHUNK = 128;
    private static final int TRANSPORT_CHUNK = 64;

    private EnergyService energy;
    /** Las redes de tuberías. */
    /** La red de cada cosa que llevan los conductos; la de energía es la de {@link #energy}. */
    private final Map<Carry, DeviceGrid> grids = grids();

    private Map<Carry, DeviceGrid> grids() {
        Map<Carry, DeviceGrid> out = new java.util.EnumMap<>(Carry.class);
        for (Carry c : Carry.values()) if (c != Carry.ENERGY) out.put(c, new DeviceGrid(d -> Pipes.part(d, c, () -> fluidsConfig), Pipes::closed, Pipes::apart));
        return out;
    }
    /** La del cable de señales; aparte de las demás porque no lleva nada. */
    private final DeviceGrid wires = new DeviceGrid(Signals::part);
    /** Todas las que siguen a los dispositivos. */
    private final List<DeviceGrid> networks = java.util.stream.Stream.concat(grids.values().stream(), java.util.stream.Stream.of(wires)).toList();
    private final Signals signals = new Signals(wires, BukkitFrontWorld::vanilla);
    private Ghost ghost;
    private java.util.function.BiConsumer<Player, Device> openDevice;
    private Links.Rules linkRules;
    private ItemEnergyRepository itemEnergy;
    private CompressionRecipes compression;
    /** Los fluidos de la última lectura buena de fluids.yml; las máquinas y las recetas lo leen cada vez. */
    private FluidsConfig fluidsConfig = FluidsConfig.NONE;
    private RecipeLoader recipeLoader;
    /** Null: hay que rehacerlo. */
    private Ways ways;
    private RecipeItems recipeItems;
    private UtilitiesRecipeSource recipeSource;
    private boolean debug;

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
        main = new MainQueue(getLogger());
        Bukkit.getScheduler().runTaskTimer(this, main::drain, 1L, 1L);
        saveDefaultConfig();
        if (addTransportLimits(getConfig())) saveConfig();
        for (String file : List.of("storage.yml", "performance.yml", "security.yml", "command-words.yml")) {
            if (!new File(getDataFolder(), file).exists()) {
                saveResource(file, false);
            }
        }
        StockFiles stock = stockFiles(this); // estos, además, reciben lo nuevo de cada versión
        List.of("energy.yml", "fluids.yml", "materials.yml", "recipes.yml").forEach(stock::sync);
        expansions = new Expansions(main, () -> recipeLoader, this::locale, () -> {
            if (isEnabled()) { // al apagar, las expansiones se van antes y la cola se vacía en onDisable
                recipeLoader.reload();
                publishRecipes();
            }
        });
        EnergyConfig energyConfig = energyConfig(); // cambiar tiers pide reiniciar: los tipos se crean con estos
        energyConfig.legacy().forEach(section -> getLogger().warning("energy.yml: '" + section
                + "' ya no se usa; sus cifras están en blocks/" + LEGACY_FILES.get(section) + ".yml"));
        blocks = new BlockRegistry(getLogger(), tier -> energyConfig.tier(tier).capacity(),
                name -> Bukkit.getPluginManager().getPlugin(name) != null); // cargados todos antes de activarse el primero
        expansions.blocks(blocks.texts());
        lang = new UtilitiesLang(this, expansions);
        lang.reload(locale());
        // Los modelos van en el jar (resourcepack/) y se registran en SackResourcePack si está instalado.
        embeddedPack = com.sack.rpgroll.common.assets.ModuleAssetSync.registerEmbeddedPack(this);
        if (embeddedPack) {
            getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenuSkin();
        // Antes de abrir la base: una restauración pedida con /rpgu restore se aplica aquí. Si falló a medias, el
        // original ya volvió a su sitio, pero no se arranca sobre una base dudosa.
        if (!Backups.applyPendingRestore(getDataFolder().toPath(), getLogger())) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            database = openDatabase(YamlConfiguration.loadConfiguration(new File(getDataFolder(), "storage.yml")));
        } catch (Exception e) {
            // Cualquier fallo (también un driver ausente o un storage.yml raro): se desactiva limpio.
            getLogger().log(Level.SEVERE, "No se pudo abrir la base de datos; RPGRoll-Utilities se desactiva.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        trust = new TrustRepository(database, main);
        trust.loadAll().exceptionally(ex -> {
            getLogger().log(Level.SEVERE, "No se pudo cargar la confianza (u_trust); solo dueños y bypass tendrán acceso.", ex);
            return null;
        });
        registry = new UtilitiesRegistry(m -> Bukkit.createBlockData(m).createBlockState() instanceof Container);
        if (getConfig().getBoolean("debug.test-devices", false)) {
            // herramientas de diagnóstico, solo si el admin las pide
            registry.register(this, new DebugBufferType());
            registry.register(this, new DebugChestType(() -> chests, d -> devices.moved(d, d)));
        }
        items = new UtilitiesItems(lang);
        journal = new Journal(database, getLogger());
        AuditLog audit = new AuditLog(database);
        var perf = performanceConfig();
        scheduler = new UtilitiesScheduler(System::nanoTime, () -> Bukkit.getWorlds().get(0).getGameTime(),
                Bukkit::getAverageTickTime, perf.getLong("max-ms-per-tick", 2) * 1_000_000L,
                perf.getInt("max-ops-per-tick", 500), audit, thresholds(perf));
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            try {
                scheduler.run();
            } finally {
                if (chests != null) chests.endTick();
            }
        }, 1L, 1L);
        DeviceDisplays displays = new DeviceDisplays(Bukkit::getWorld);
        DeviceService devices = new DeviceService(database, new DeviceRepository(database), journal,
                audit, index, new ChunkMarkers(), displays, items,
                registry, Stacks.BUKKIT, main, scheduler, Bukkit::getWorld,
                Bukkit.getPluginManager()::callEvent, this::closeMenusOf);
        devices.notifier((pl, key) -> lang.send(pl, key));
        this.devices = devices;
        energy = new EnergyService(energyConfig);
        energy.access((who, owner, access) -> DeviceListener.canAccess(who, owner, access, trust, true), trust::version);
        networks.forEach(g -> g.access((who, owner, access) -> DeviceListener.canAccess(who, owner, access, trust, true), trust::version));
        devices.lifecycle(d -> {
            energy.onActivate(d);
            networks.forEach(g -> g.activate(d));
            if (farChests != null && Pipes.sees(d.type)) farChests.arrived(d);
            if (d.type instanceof MonitorType && counts != null) counts.arrived(d);
            if (d.type instanceof Fronted) fronts.show(d);
            if (d.type instanceof DriveType t) t.arrived(d);
            if (orders != null) orders.arrived(d);
            stored(d);
            if (stores != null) stores.arrived(d);
        }, d -> {
            energy.onDeactivate(d);
            networks.forEach(g -> g.deactivate(d));
            if (farChests != null && Pipes.sees(d.type)) farChests.left(d);
            if (d.type instanceof MonitorType && counts != null) counts.left(d);
            fronts.hide(d);
            if (d.type instanceof DriveType t) t.left(d);
            if (orders != null) orders.left(d);
            stored(d);
            if (stores != null) stores.left(d);
        });
        CableDisplays arms = new CableDisplays(index, displays, main, getLogger(), () -> fluidsConfig, BukkitChestWorld::isChest);
        ChestArms chestArms = new ChestArms(index, arms::refresh, () -> {
            if (netChests != null) netChests.forget(); // las redes se montan después
        }, BukkitChestWorld::isChest);
        energy.onChange(arms::refresh); // también al cargar el chunk: es una activación
        networks.forEach(g -> g.onChange(arms::refresh));
        scheduler.addSystemTask("pipes", 10, now -> networks.forEach(DeviceGrid::recheck));
        scheduler.addSystemTask("signals", 1, now -> signals.tick());
        PortableBattery battery = new PortableBattery(lang, energyConfig.tier(1).capacity());
        itemEnergy = new ItemEnergyRepository(database, main);
        itemEnergy.registerType(PortableBattery.ID, battery.capacity());
        scheduler.addSystemTask("energy", energyConfig.intervalTicks(), energy::cycle);
        // Un solo refresco para todos los menús abiertos: se recorren los jugadores, no hay tarea por menú.
        scheduler.addSystemTask("menu-energy", 20, now -> {
            for (var p : Bukkit.getOnlinePlayers()) {
                if (GUIListener.getActiveGUI(p) instanceof DeviceGui g) g.refreshEnergy();
            }
        });
        var prompts = new ChatPromptManager(this, lang);
        gameNames = new GameNames(getLogger()::warning);
        gameNames.load(getDataFolder().toPath().resolve("names"), Bukkit.getMinecraftVersion(), getConfig().getBoolean("indexer.download-names", true));
        getServer().getPluginManager().registerEvents(prompts, this);
        // La única sección del núcleo en la fase 1: administrar dispositivos, solo para admins.
        registry.registerSection(this, new MenuSection("admin", 900,
                new ItemBuilder(Material.COMMAND_BLOCK).setName(lang.component("menu.main.admin_name"))
                        .setLore(lang.component("menu.main.admin_lore")).build(),
                "rpgutilities.admin", p -> new AdminDevicesMenu(p, lang, index, prompts, audit, devices,
                        main, () -> new com.sack.rpgroll.utilities.gui.MainMenu(p, lang, registry).open()).open()));
        // La carga de los ítems va en el mismo volcado que los dispositivos (R12): si no, el búfer de una estación y la
        // reserva del ítem se guardarían en momentos distintos y una caída entre ambos crearía energía.
        // También tras cada guardado inmediato de un dispositivo (descarga, cierre del menú, rotura), por lo mismo.
        java.util.function.Supplier<java.util.concurrent.CompletableFuture<?>> flushItems = () -> itemEnergy.flush()
                .whenComplete((v, ex) -> {
                    if (ex != null) {
                        getLogger().log(Level.WARNING, "No se pudo guardar la carga de los ítems; se reintenta en el próximo volcado.", ex);
                    }
                });
        flusher = new Flusher(index, devices, flushItems);
        saves = new PlayerSaves(devices::flushMoves, audit, this::itemKey);
        disks = new DiskStore(new DiskRepository(database), Stacks.BUKKIT, ItemStack::asOne, t -> diskBytes.getOrDefault(t, 0L), main, System::currentTimeMillis);
        diskItems = new DiskItems(items, lang, Stacks.BUKKIT, () -> ItemStack.of(Material.PAPER),
                id -> blocks.look(id).orElseGet(() -> BlockLook.of(id)).model(), diskBytes::containsKey,
                id -> registry.get(id).filter(DriveType.class::isInstance).isPresent());
        devices.companion(disks, disks);
        devices.onDeleted(disks::removedDrive);
        DriveClicks driveClicks = new DriveClicks(disks, diskItems, Stacks.BUKKIT, saves, audit, d -> index.at(d.pos).orElse(null) == d);
        getServer().getPluginManager().registerEvents(new DiskGuard(diskItems, items, disks, id -> registry.get(id).filter(DriveType.class::isInstance).isPresent()), this);
        devices.afterImmediateSave(() -> {
            flushItems.get();
            saves.players();
        });
        long flushTicks = Math.max(1, YamlConfiguration.loadConfiguration(new File(getDataFolder(), "storage.yml"))
                .getLong("flush-seconds", 30)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            flusher.run();
            saves.players();
        }, flushTicks, flushTicks);
        DeviceRepository rows = new DeviceRepository(database);
        long started = System.currentTimeMillis();
        java.util.Set<java.util.UUID> known = java.util.Set.of();
        try { // antes de que ninguna máquina pueda recoger del suelo algo que ya está en otra
            known = rows.absorbed().join();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "No se pudo leer u_absorbed; lo recogido antes de una caída puede repetirse.", e);
        }
        Absorbed absorbed = new Absorbed(known);
        absorbed.sweep(Bukkit.getWorlds());
        getServer().getPluginManager().registerEvents(absorbed, this);
        scheduler.addSystemTask("absorbed", 20, now -> devices.saveAbsorbed());
        scheduler.addSystemTask("absorbed-old", 12_000, now -> rows.forgetAbsorbed(started, System.currentTimeMillis()).exceptionally(ex -> {
            getLogger().log(Level.WARNING, "No se pudo limpiar u_absorbed; se reintenta en diez minutos.", ex);
            return null;
        }));
        chests(devices, audit, chestArms);
        devices.registerJournalHandlers(journal);
        BiPredicate<Player, Device> canUse = (p, d) -> DeviceListener.allowed(p, d, trust, true, "rpgutilities.machine.use");
        BiPredicate<Device, Device> mutual = (a, b) -> DeviceListener.canAccess(a.owner, b.owner, b.access, trust, true)
                && DeviceListener.canAccess(b.owner, a.owner, a.access, trust, true);
        MachineMenu.Blueprint blueprint = multiblocks(devices, displays, mutual);
        BukkitFrontWorld front = new BukkitFrontWorld(signals::on);
        wall = new DrawerWall(index, mutual, front::now);
        PipeFx fx = new PipeFx(() -> pipeFx && scheduler.level() == DegradeLevel.NORMAL, front::now);
        PipeStats pipeStats = new PipeStats(front::now);
        PipeRoutes[] routing = new PipeRoutes[1]; // los extremos envían por ella y ella les entrega
        ends = new EndWork(chests, () -> routing[0], new ChestPermit(front, chests::halves), front, () -> recipeItems, Stacks.BUKKIT,
                d -> index.at(d.pos).orElse(null) == d && d.location().getBlock().getType() == d.type.carrier(),
                (end, items, out) -> {
                    pipeStats.record(end, items);
                    fx.moved(end, out);
                });
        Valves valves = new Valves(front, front::now);
        linkRules = linkRules();
        Links links = new Links(index, () -> linkRules, mutual);
        Crossings crossings = new Crossings(front, front::now, () -> recipeItems, Stacks.BUKKIT, links, grids.get(Carry.ITEM)::crossings, energy::loops);
        energy.crossings(links::receivers, d -> crossings.lets(d, Carry.ENERGY), (from, to, n) -> crossings.passed(from, to, Carry.ENERGY, n));
        energy.onMoved(d -> devices.moved(d, d));
        PipeRoutes routes = routing[0] = new PipeRoutes(grids.get(Carry.ITEM), mutual, devices::moved, ends::target, Stacks.BUKKIT, crossings);
        netChests = new NetChests(grids.get(Carry.ITEM), chests, crossings, wall, () -> indexerMax, front::now);
        farChests();
        counts = new NetCounts(netChests, chests, mutual, front, () -> recipeItems, Stacks.BUKKIT, ItemStack::asOne, System::nanoTime, farChests);
        IndexerMenus indexerMenus = new IndexerMenus();
        TerminalAccess rights = terminalRights = new TerminalAccess(canUse, BukkitChestWorld::mayUse, index);
        WirelessReach reach = new WirelessReach(index, netChests, rights, p -> activeChunks == null ? index.at(p).isPresent() : activeChunks.test(p.chunk()));
        Withdraw withdraw = new Withdraw(netChests, chests, rights, Stacks.BUKKIT, this::itemKey, audit, saves);
        if (farChests != null) {
            farFetch = new FarFetch(ChunkLoads.bukkit(this), withdraw, farChests, netChests, chests, activeChunks,
                    (p, d) -> IndexerMenu.usable(p, d, index, (who, x) -> rights.may(who, x, TerminalAccess.Right.SEE))
                            || p.isConnected() && reach.of(p, d.id, d.pos) == WirelessReach.Why.OK, System::currentTimeMillis);
            scheduler.addSystemTask("indexer-far", 5, now -> farFetch.tick());
        }
        scheduler.addSystemTask("orders", 100, now -> orders.sweep());
        TextDialog.Ask textAsk = TextDialog.ask(lang, main);
        IndexerMenu.Ask searchAsk = (p, d, current, then) -> SearchDialog.show(p, lang, items.create(d.type, 1), current, main, then);
        Function<ItemStack, String> orderKey = s -> orderKey(recipeItems, s, x -> items.idOf(x).orElse(null));
        orders = new Orders(new Orders.Tools(() -> orderRules, this::ways, () -> recipeItems, orderKey, ItemStack::asOne, crafting, Stacks.BUKKIT, netChests, chests,
                () -> farFetch, rights, front, mutual, index::at, Bukkit::getPlayer, this::terminalOf, saves, devices::moved, audit, this::orderNote,
                index::byId, at -> activeChunks == null ? index.at(at).isPresent() : activeChunks.test(at.chunk()), devices::dormant, System::currentTimeMillis,
                () -> !processors().isEmpty()));
        OrderGui.Kit orderKit = new OrderGui.Kit(orders, new Asks(this::ways, orders, s -> recipeItems.exactKey(s), () -> orderLimits,
                task -> getServer().getScheduler().runTaskAsynchronously(this, task), main), this::ways, () -> recipeItems, Stacks.BUKKIT, indexerMenus, rights, textAsk, searchAsk,
                (p, k) -> gameNames.text(recipeItems.icon(new UtilRecipe.Part(k, 1)), p.locale()) + " " + k, this::stationIcon, canUse, () -> orderMost, () -> orderRules.perSecond(), f -> fluidIcons.name(f));
        IndexerMenu.Tools indexerTools = new IndexerMenu.Tools((p, d) -> new Session(p.getUniqueId().equals(d.owner), d, new Stock(Stacks.BUKKIT, ItemStack::asOne,
                s -> gameNames.text(s, p.locale()) + " " + itemKey(s)), netChests, chests, at -> rights.reaches(p, d, at), Stacks.BUKKIT, System::nanoTime, farChests),
                withdraw, new Deposit(netChests, chests, rights, Stacks.BUKKIT, saves), farFetch, Stacks.BUKKIT,
                searchAsk, indexerMenus, rights,
                new PeopleMenu.Tools(textAsk, name -> Optional.ofNullable(Players.find(name)).map(org.bukkit.OfflinePlayer::getUniqueId).orElse(null)), orderKit);
        scheduler.addSystemTask("indexer", 1, elapsed -> {
            indexerMenus.tick(elapsed, INDEXER_NANOS);
            if (farChests != null) farChests.turn();
            counts.tick(elapsed, MONITOR_NANOS);
        });
        trashLog = new TrashLog(audit, this::itemKey);
        scheduler.addSystemTask("trash-log", 1_200, now -> trashLog.minute());
        scheduler.addSystemTask("player-saves", 20, now -> saves.second());
        scheduler.addSystemTask("drawer-fronts", 1, now -> fronts.tick());
        List<FluidRoutes> liquids = List.of(
                new FluidRoutes(Carry.FLUID, grids.get(Carry.FLUID), mutual, devices::moved, front::now, valves, crossings),
                new FluidRoutes(Carry.EXPERIENCE, grids.get(Carry.EXPERIENCE), mutual, devices::moved, front::now, valves, crossings));
        pusher = new ItemPusher(index, mutual, devices::moved,
                new FluidPusher(() -> fluidsConfig, tier -> energyConfig.tier(tier).fluidTransfer(), liquids), routes::send);
        loadFluids();
        machineTypes = (spec, look) -> new MachineType(spec, energyConfig, () -> recipeLoader.machines(), () -> recipeItems,
                pusher::push, look, () -> fluidsConfig, java.util.random.RandomGenerator::getDefault);
        getServer().getPluginManager().registerEvents(front, this);
        BukkitZoneWorld zone = new BukkitZoneWorld(signals::on);
        blockTypes = (d, look) -> switch (d.type()) {
            case "miner" -> new ItemMachineType(d, energyConfig, new MinerWork(d, front, p -> index.at(p).isPresent()),
                    () -> recipeItems, pusher::push, look);
            case "placer" -> new ItemMachineType(d, energyConfig, new PlacerWork(d, front, () -> recipeItems),
                    () -> recipeItems, pusher::push, look);
            case "user" -> new ItemMachineType(d, energyConfig, new UserWork(d, front, p -> index.at(p).isPresent(), () -> recipeItems,
                    Gear.BUKKIT, Stacks.BUKKIT, Math::random), () -> recipeItems, pusher::push, look);
            case "fisher" -> new ItemMachineType(d, energyConfig, new FisherWork(d, front, () -> recipeItems, Math::random),
                    () -> recipeItems, pusher::push, look);
            case "collector" -> new ZoneType(d, energyConfig, d.world().experience() ? new OrbCollector(d, zone)
                    : new ItemCollector(d, zone, () -> recipeItems, Stacks.BUKKIT), zone, () -> recipeItems, pusher::push, look);
            case "feeder" -> new ZoneType(d, energyConfig, new Feeder(d, zone, () -> recipeItems, Stacks.BUKKIT), zone,
                    () -> recipeItems, pusher::push, look);
            case "detector" -> new DetectorType(d, energyConfig, zone, look);
            case "tank" -> new TankType(d, look, () -> fluidsConfig, () -> recipeItems, pusher::push);
            case "pump" -> new PumpType(d, energyConfig, look, () -> fluidsConfig, () -> recipeItems, pusher::push, PumpWorld.BUKKIT);
            case "machine", "multiblock" -> new MachineType(new MachineSpec(d.id(), d.tier(), d.inputs(), d.outputs(), d.onePerIngredient(),
                    d.tanks()), energyConfig, () -> recipeLoader.machines(), () -> recipeItems, pusher::push, look, () -> fluidsConfig,
                    java.util.random.RandomGenerator::getDefault, d.strict(), d.body());
            case "repairer" -> new ItemMachineType(d, energyConfig, new RepairWork(d, Gear.BUKKIT, Stacks.BUKKIT), () -> recipeItems,
                    pusher::push, look);
            case "enchanter" -> new ItemMachineType(d, energyConfig, new EnchantWork(d, Gear.BUKKIT, Stacks.BUKKIT), () -> recipeItems,
                    pusher::push, look);
            case "disenchanter" -> new ItemMachineType(d, energyConfig, new DisenchantWork(d, Gear.BUKKIT, Stacks.BUKKIT,
                    () -> recipeItems), () -> recipeItems, pusher::push, look);
            case "crafter" -> new ItemMachineType(d, energyConfig, new CraftWork(d, Stacks.BUKKIT, () -> recipeItems, crafting),
                    () -> recipeItems, pusher::push, look);
            case "extractor", "inserter", "transfer_node" -> new EndType(d, look, ends::tick,
                    s -> Upgrades.FILTER.equals(recipeItems.keyOf(s)));
            case "valve" -> new ValveType(d, look, valves);
            case "link" -> new LinkType(d, energyConfig, look, crossings::works);
            case "bridge" -> new BridgeType(d, energyConfig, look, crossings::works);
            case "signal" -> new SignalType(d, look);
            case "indexer", "terminal" -> new IndexerType(d, look);
            case "range" -> new RangeType(d, look);
            case "monitor" -> new MonitorType(d, look, counts::of, zone, () -> recipeItems, Stacks.BUKKIT, fronts::changed);
            case "crafting_processor" -> new ProcessorType(d, energyConfig, look, Stacks.BUKKIT, orderKey,
                    s -> items.idOf(s).flatMap(registry::get).filter(TableType.class::isInstance).map(DeviceType::tier).orElse(0), orders::tick);
            case "chest" -> new ChestType(d, look, Stacks.BUKKIT, devices::moved);
            case "drive" -> new DriveType(d, energyConfig, look, Stacks.BUKKIT, disks, diskItems, () -> recipeItems, devices::moved, fronts::changed);
            case "trash" -> new TrashType(d, look, () -> fluidsConfig, () -> recipeItems, Stacks.BUKKIT, trashLog, devices::moved);
            case "drawer_controller" -> new ControllerType(d, look, wall, Stacks.BUKKIT);
            case "drawer" -> new DrawerType(d, look, Stacks.BUKKIT, compacting, x -> {
                devices.moved(x);
                fronts.changed(x);
            });
            case "switch" -> new SwitchType(d, look, front, x -> {
                grids.get(Carry.ITEM).deactivate(x);
                grids.get(Carry.ITEM).activate(x);
            });
            case "sorter" -> new SorterType(d, energyConfig, () -> recipeItems, Stacks.BUKKIT, pusher, look);
            default -> energyType(d, energyConfig, look, itemEnergy, battery::withCharge, energy::refreshRole,
                    () -> fluidsConfig, () -> recipeItems);
        };
        fluidIcons = new FluidIcons(lang, () -> fluidsConfig, () -> recipeItems, Stacks.BUKKIT, this::locale, new Emptying(front::now,
                (who, d, what) -> audit.record(who.getName(), "device.tank.emptied", d.id.toString(), what)), (p, d) -> {
            devices.moved(d);
            saves.touch(p);
        });
        CrossingMenu.Tools crossingTools = new CrossingMenu.Tools(crossings, links, () -> recipeItems, Stacks.BUKKIT,
                d -> grids.values().forEach(g -> g.refresh(d)), d -> rows.byOwner(d.owner, receiverTypes((LinkType) d.type), Links.of(d)),
                registry::get, (p, d) -> openDevice.accept(p, d));
        // recipeLoader y recipeItems se leen al abrir el menú: se crean más abajo, con los materiales.
        openDevice = (p, d) -> {
            if (d.type instanceof SwitchType t) { // sin menú: el clic es la palanca
                t.toggle(d);
                p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_LEVER_CLICK, 0.6f, SwitchType.open(d) ? 1.2f : 0.8f);
                p.sendActionBar(lang.component(SwitchType.open(d) ? "device.switch.open" : "device.switch.closed"));
                return;
            }
            (switch (d.type) {
            case TableType t -> new TableMenu(p, d, lang, index, trust, main, canUse, () -> recipeLoader.current(),
                    recipeItems, Stacks.BUKKIT, prompts, s -> gameNames.text(s, p.locale()), "");
            case WorkMachine t -> new MachineMenu(p, d, lang, index, trust, main, canUse, this::stationIcon, fluidIcons, blueprint,
                    registry.get("crafting_processor").isPresent() ? orders : null);
            case EndType t -> new EndMenu(p, d, lang, index, trust, main, canUse,
                    new EndMenu.Tools(ends, pipeStats, () -> recipeItems, Stacks.BUKKIT));
            case ValveType t -> new ValveMenu(p, d, lang, index, trust, main, canUse, fluidIcons, valves);
            case LinkType t when t.receives(d) -> new ReceiverMenu(p, d, lang, index, trust, main, canUse, crossingTools);
            case Crossing t -> new CrossingMenu(p, d, lang, index, trust, main, canUse, crossingTools);
            case ChestType t -> new ChestMenu(p, d, lang, index, trust, main, canUse, new ChestMenu.Tools(Stacks.BUKKIT, saves, indexerTools.ask(),
                    s -> gameNames.text(s, p.locale()) + " " + itemKey(s), this::showChest));
            case TrashType t -> new TrashMenu(p, d, lang, index, trust, main, canUse, new TrashMenu.Tools(Stacks.BUKKIT, saves, () -> recipeItems,
                    fluidIcons, trashLog));
            case DrawerType t -> new DrawerMenu(p, d, lang, index, trust, main, canUse, Stacks.BUKKIT, (who, x) -> deviceListener.pick(who, x));
            case DriveType t -> new DriveMenu(p, d, lang, index, trust, main, canUse, new DriveMenu.Tools(driveClicks, diskItems,
                    (menu, back) -> new FilterMenu(p, d, lang, index, canUse, () -> recipeItems, Stacks.BUKKIT, back).open(), (who, x) -> deviceListener.pick(who, x)));
            case IndexerType t -> new IndexerMenu(p, d, lang, index, trust, main, indexerTools);
            case ControllerType t -> new IndexerMenu(p, d, lang, index, trust, main, indexerTools);
            case MonitorType t -> new MonitorMenu(p, d, lang, index, trust, main, canUse, Stacks.BUKKIT, indexerTools.people().ask());
            case ProcessorType t -> new ProcessorMenu(p, d, lang, index, trust, main, orderKit);
            case DetectorType t -> new DetectorMenu(p, d, lang, index, trust, main, canUse);
            case OneTankType t -> new FluidDeviceMenu(p, d, lang, index, trust, main, canUse, this::stationIcon, fluidIcons);
            default -> new DeviceMenu(p, d, lang, index, trust, main, canUse, fluidIcons);
            }).open();
        };
        deviceListener = new DeviceListener(devices, index, items, registry, placementRules(), trust, lang,
                openDevice,
                Bukkit.getPluginManager()::callEvent);
        deviceListener.drawers(new DrawerClicks(Stacks.BUKKIT, front::now, saves));
        deviceListener.drives(driveClicks);
        deviceListener.terminals(rights);
        wireless = new WirelessItem(items, lang, index, rights, reach, () -> ItemStack.of(Material.PAPER),
                id -> blocks.look(id).orElseGet(() -> BlockLook.of("terminal_wireless")).model(), wirelessTypes::contains, b -> b.getType().isInteractable(),
                (p, to) -> index.byId(to.terminal()).ifPresent(d -> new IndexerMenu(p, d, lang, index, trust, main, indexerTools, true, who -> {
                    WirelessReach.Why why = reach.of(who, to.terminal(), to.where());
                    return why == WirelessReach.Why.OK ? null : WirelessItem.key(why);
                }).open()));
        getServer().getPluginManager().registerEvents(wireless, this);
        deviceListener.upgrades(new ChestUpgrade(devices, items, registry, saves, audit));
        getServer().getPluginManager().registerEvents(deviceListener, this);
        guard = new DeviceGuardListener(index, devices, explosionPolicy());
        getServer().getPluginManager().registerEvents(guard, this);
        var repo = new DeviceRepository(database);
        var admin = new RpguAdminCommands(lang, getDataFolder().toPath(), database, repo, index, devices, audit, items,
                registry, scheduler, main, adminHost());
        admin.disks(new DiskRescue(lang, disks, diskItems, Stacks.BUKKIT, saves, audit, Players::find, Bukkit::getPlayer, () -> keepLost, System::currentTimeMillis));
        admin.orders(new OrderAdmin(lang, repo, orders, () -> {
            java.util.Set<String> all = new java.util.HashSet<>(processors());
            all.add("crafting_processor"); // los de un Storage apagado siguen en la base
            return all;
        }, index::byId, com.sack.rpgroll.utilities.gui.DeviceMenu::nameOf, k -> com.sack.rpgroll.utilities.gui.OrderGui.name(recipeItems, Stacks.BUKKIT, k), main));
        scheduler.addSystemTask("disks-lost", 12_000, now -> disks.forgetLost(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(keepLost)).exceptionally(ex -> {
            getLogger().log(Level.WARNING, "No se pudieron borrar los discos perdidos hace tiempo; se reintenta en diez minutos.", ex);
            return 0;
        }));
        admin.extraItem(PortableBattery.ID, battery::create);
        admin.energy(energy);
        var meter = new com.sack.rpgroll.utilities.energy.EnergyMeter(lang, energy, index);
        admin.extraItem(com.sack.rpgroll.utilities.energy.EnergyMeter.ID, meter::create);
        getServer().getPluginManager().registerEvents(meter, this);
        Function<Device, FarChests.Seen> seen = d -> farChests != null ? farChests.seen(d) : new FarChests.Seen(netChests.of(d).size(), 0);
        FlowMeter flow = new FlowMeter(lang, grids.values(), index, (p, d) -> new NetMenu(p, d, lang, new NetMenu.Tools(
                grids.get(Carry.ITEM), ends, pipeStats, liquids, valves, this::stationIcon, fluidIcons, grids.values(), crossings, seen)).open(), signals);
        admin.extraItem(FlowMeter.ID, flow::create);
        admin.pipes(grids.get(Carry.ITEM), pipeStats, liquids, grids.values(), crossings, seen);
        getServer().getPluginManager().registerEvents(flow, this);
        MaterialsConfig materialsConfig = MaterialsConfig.load(
                YamlConfiguration.loadConfiguration(new File(getDataFolder(), "materials.yml")), Material::isBlock,
                // los bloques de la base se registran más abajo, con registerBlocks: sus ids de serie cuentan ya
                id -> registry.get(id).isPresent() || UtilitiesPlugin.class.getResource("/blocks/" + id + ".yml") != null);
        materialsConfig.problems().forEach(k -> getLogger().warning("materials.yml: '" + k + "' no es válido o ya es el id de un dispositivo; se omite."));
        MaterialItems materials = new MaterialItems(lang, materialsConfig);
        registry.reserve(materials.ids()); // las expansiones que llegan después no pueden pisarlos
        materials.ids().forEach(id -> admin.extraItem(id, () -> materials.create(id, 1)));
        compression = new CompressionRecipes(materials, materialsConfig.bases(), ItemStack::new);
        registerRecipes(getServer(), compression, this::firstTable);
        getServer().getPluginManager().registerEvents(compression, this);
        // Un id de Utilities vale de ingrediente si es un material o un comprimido; de salida, si es cualquier ítem de
        // /rpgu give (dispositivos incluidos) menos el de depuración. La capacidad es la de la mesa ya registrada: cambiar
        // tiers pide reiniciar. Se evalúa en cada carga, cuando ya llegaron los tipos de las expansiones.
        List<UtilRecipe> fixedRecipes = new java.util.ArrayList<>(List.of(FirstTableRecipe.recipe()));
        fixedRecipes.addAll(compression.recipes());
        var fixedIds = fixedRecipes.stream().map(UtilRecipe::id).collect(java.util.stream.Collectors.toSet());
        recipeLoader = new RecipeLoader(new File(getDataFolder(), "recipes.yml"), s -> RecipesConfig.load(s, id -> materials.has(id) || diskBytes.containsKey(id),
                id -> !DebugBufferType.ID.equals(id) && !DebugChestType.ID.equals(id) && (registry.get(id).isPresent() || admin.extraItems().containsKey(id)),
                fixedIds, this::tableCapacity, Material::isItem, this::recipeMachine, recipeImports(), fixedRecipes,
                id -> fluidsConfig.get(id) != null),
                fixedRecipes, getLogger());
        getServer().getPluginManager().registerEvents(new VanillaGuardListener(materials, compression::accepts), this);
        var rpgu = new RpguCommand(lang, repo, trust, main, p -> new com.sack.rpgroll.utilities.gui.MainMenu(p, lang, registry).open(),
                (p, text) -> openRecipes(p, text, prompts), admin);
        BrigadierCommands.register(this, "rpgutilities", lang.raw("command.description"), List.of("rpgu"), rpgu, rpgu,
                "rpgutilities.use");
        var extras = admin.extraItems(); // los mismos que /rpgu give
        newItem = (id, factory) -> {
            if (extras.containsKey(id) || registry.get(id).isPresent()) throw new IllegalArgumentException("Id de ítem duplicado: " + id);
            registry.reserve(List.of(id));
            admin.extraItem(id, factory);
        };
        // Cada llamada crea un ítem nuevo (una batería, con su propia reserva); un id desconocido da vacío.
        Function<String, Optional<ItemStack>> create = id -> extras.containsKey(id)
                ? Optional.of(extras.get(id).get()) : registry.get(id).map(t -> items.create(t, 1));
        recipeItems = new RecipeItems(id -> id.startsWith(UtilRecipe.FLUID)
                ? Optional.of(fluidIcons.item(id.substring(UtilRecipe.FLUID.length()))) : create.apply(id), i -> materials.idOf(i).or(() -> diskItems.blankId(i)), i -> items.idOf(i).isPresent(), ItemStack::new,
                Stacks.BUKKIT, PotionKeys::of, PotionKeys::create);
        registry.registerSection(this, new MenuSection("recipes", 100,
                new ItemBuilder(Material.KNOWLEDGE_BOOK).setName(lang.component("menu.main.recipes_name"))
                        .setLore(lang.component("menu.main.recipes_lore")).build(),
                "rpgutilities.use", p -> openRecipes(p, "", prompts)));
        // La estación se pide en cada llamada: el nombre sigue al idioma de después de /rpgu reload.
        recipeSource = new UtilitiesRecipeSource(recipeLoader::current, recipeItems, this::recipeStation, lang, getLogger(),
                fluidIcons::notes);
        // /dar utilities:<id>
        Things.give(this, "utilities", () -> {
            var ids = new java.util.ArrayList<>(registry.ids());
            ids.addAll(extras.keySet());
            return ids;
        }, create);
        UtilitiesApi api = new ApiImpl();
        api.registerBlocks(this); // energía, mesas, tanques, bomba y los que añada el dueño; antes que los de las expansiones
        // La mesa T1 acaba de registrarse: el registerRecipes de arriba aún no la tenía
        firstTable().ifPresent(t -> FirstTableRecipe.register(getServer(), t));
        getServer().getServicesManager().register(UtilitiesApi.class, api, this, ServicePriority.Normal);
        getServer().getServicesManager().register(ChargeableItems.class, itemEnergy, this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(this, this);
        // Los chunks ya cargados y el diario esperan a ServerLoadEvent: entonces ya registraron sus tipos todas las
        // expansiones (antes, sus dispositivos se tomarían por desconocidos y se dejarían sin activar).
    }

    /** Las máquinas de varios bloques: cuáles están enteras, cómo se ven y el plano que enseña su menú. */
    private MachineMenu.Blueprint multiblocks(DeviceService devices, DeviceDisplays displays, BiPredicate<Device, Device> mutual) {
        Ghost[] ghost = new Ghost[1]; // cada uno necesita al otro
        Multiblocks all = new Multiblocks(index, main, mutual, p -> {
            World w = Bukkit.getWorld(p.world());
            return w == null || w.getBlockAt(p.x(), p.y(), p.z()).isReplaceable();
        }, new Multiblocks.Effects() {
            @Override public void redraw(Device d) {
                if (index.byId(d.id).orElse(null) == d) displays.ensureOne(d);
            }

            @Override public boolean hides(Device c) { return c.type instanceof MachineType m && m.big(); }

            @Override public void formed(Device c, java.util.Set<BlockPos> pieces, boolean now) {
                energy.extent(c, pieces);
                networks.forEach(g -> g.extent(c, pieces));
                if (inPlay(c)) {
                    energy.onActivate(c);
                    networks.forEach(g -> g.activate(c));
                }
                World w = now ? Bukkit.getWorld(c.pos.world()) : null;
                if (w == null) return;
                w.playSound(c.location().add(0.5, 0.5, 0.5), Sound.BLOCK_BEACON_ACTIVATE, 1, 1.2f);
                for (BlockPos p : pieces) w.spawnParticle(Particle.ELECTRIC_SPARK, p.x() + 0.5, p.y() + 0.5, p.z() + 0.5, 3, 0.5, 0.5, 0.5, 0);
            }

            @Override public void broken(Device c, java.util.Set<BlockPos> pieces) { waiting(c); }

            @Override public void waiting(Device c) {
                energy.onDeactivate(c);
                energy.extent(c, java.util.Set.of());
                networks.forEach(g -> {
                    g.deactivate(c);
                    g.extent(c, java.util.Set.of());
                });
            }

            @Override public void changed(Device c) { ghost[0].changed(c); }

            @Override public void placed(Player p, Device c) {
                orders.placed(c);
                ghost[0].show(p, c);
            }
        });
        ghost[0] = new Ghost(all::missing, all::piece, d -> index.byId(d.id).orElse(null) == d, new BukkitGhost(this, this::stationIcon));
        this.ghost = ghost[0];
        activeChunks = all::active;
        devices.presence(all);
        scheduler.addSystemTask("multiblocks", 100, now -> all.sweep());
        scheduler.addSystemTask("multiblock-ghost", 20, now -> ghost[0].tick());
        return new MachineMenu.Blueprint() {
            @Override public Map<BlockPos, Multiblocks.Need> missing(Device d) { return all.missing(d); }
            @Override public String piece(Device d, BlockPos at) { return all.piece(d, at); }
            @Override public void show(Player p, Device d) { ghost[0].show(p, d); }
        };
    }

    /** Las secciones de generadores que tuvo energy.yml y el archivo de blocks/ que las sustituye. */
    private static final Map<String, String> LEGACY_FILES = Map.of("coal", "gen_coal", "solar", "solar_panel",
            "lava", "gen_lava", "combustion", "gen_combustion", "biomass", "gen_biomass");

    /**
     * El tipo de un dispositivo de energía o de una mesa de blocks/; null si el tipo es otro. Aparte de onEnable para que
     * ResourcePackTest compruebe el arte con los mismos tipos: uno nuevo sin modelo hace fallar la prueba.
     */
    static DeviceType energyType(BlockDef d, EnergyConfig c, Supplier<BlockLook> look, ChargeableItems charge,
            java.util.function.BiFunction<ItemStack, Long, ItemStack> relore,
            java.util.function.Consumer<com.sack.rpgroll.utilities.device.Device> roleChanged,
            Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items) {
        return switch (d.type()) {
            case "cable" -> new CableType(d, c, look);
            case "pipe" -> new PipeType(d, look);
            case "conduit" -> new ConduitType(d, c, look);
            case "frame" -> new com.sack.rpgroll.utilities.multiblock.FrameType(d, look);
            case "generator_fuel" -> new FuelGenerator(d, c, look);
            case "solar" -> new SolarPanel(d, c, look);
            case "generator_lava" -> new LavaGenerator(d, c, look);
            case "generator_combustion" -> new CombustionGenerator(d, c, look, fluids, items);
            case "battery" -> new com.sack.rpgroll.utilities.energy.storage.BatteryType(d, c, look);
            case "charging_station" -> new ChargingStation(d, c, look, charge, relore, roleChanged);
            case "table" -> new TableType(d, c, look);
            default -> null;
        };
    }

    private YamlConfiguration performanceConfig() {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), "performance.yml"));
    }

    /** Lee energy.yml; lo inválido se anota en el log y queda el valor por defecto. */
    private EnergyConfig energyConfig() {
        EnergyConfig c = EnergyConfig.load(YamlConfiguration.loadConfiguration(new File(getDataFolder(), "energy.yml")));
        c.problems().forEach(k -> getLogger().warning("energy.yml: '" + k + "' no es válido; se usa el valor por defecto."));
        return c;
    }

    private static boolean inPlay(Device d) {
        return d.state != DeviceState.PAUSED && d.state != DeviceState.ERROR;
    }

    /** Lee fluids.yml. Un fluido no válido se omite y queda en el log; si el YAML está roto, siguen los de antes. */
    private void loadFluids() {
        readFluids().ifPresent(c -> {
            c.problems().forEach(k -> getLogger().warning("fluids.yml: '" + k + "' no es válido; se omite ese fluido."));
            fluidsConfig = c;
        });
    }

    private Optional<FluidsConfig> readFluids() {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(new File(getDataFolder(), "fluids.yml"));
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException e) {
            getLogger().log(Level.WARNING, "No se pudo leer fluids.yml; los fluidos no cambian.", e);
            return Optional.empty();
        }
        YamlConfiguration stock = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(getResource("fluids.yml"),
                java.nio.charset.StandardCharsets.UTF_8));
        return Optional.of(FluidsConfig.load(y, stock, Material::isItem, Material::isBlock));
    }

    private StockFiles stockFiles(Plugin owner) {
        return new StockFiles(owner.getDataFolder().toPath(), JarResources.of(owner), owner.getName(), getLogger());
    }

    private static DegradeLevel.Thresholds thresholds(YamlConfiguration perf) {
        return new DegradeLevel.Thresholds(perf.getDouble("degrade.reduced-fx-mspt", 40),
                perf.getDouble("degrade.slow-mspt", 45), perf.getDouble("degrade.pause-mspt", 48));
    }

    private PlacementRules placementRules() {
        return new PlacementRules(limit("", 50, 16), limit("cables-", 2000, 256), limit("transport-", TRANSPORT_PLAYER, TRANSPORT_CHUNK), limit("storage-", STORAGE_PLAYER, STORAGE_CHUNK),
                new HashSet<>(getConfig().getStringList("disabled-worlds")));
    }

    private PlacementRules.Limit limit(String group, int player, int chunk) {
        return new PlacementRules.Limit(getConfig().getInt("limits." + group + "per-player", player),
                getConfig().getInt("limits." + group + "per-chunk", chunk));
    }

    private static final String FX_NOTE = "Un destello donde un extractor o un insertador mueve algo; se apaga solo si el servidor va justo.";

    /** Pone en un config.yml de antes de la 1.1.0 los destellos, los límites de Transport, los enlaces y el indexador; si ya estaba todo, falso. */
    static boolean addTransportLimits(org.bukkit.configuration.file.FileConfiguration c) {
        boolean added = false;
        if (!c.contains("effects.pipes", true)) {
            c.set("effects.pipes", true);
            c.setComments("effects.pipes", java.util.List.of(FX_NOTE));
            added = true;
        }
        if (!c.contains("limits.transport-per-player", true) && !c.contains("limits.transport-per-chunk", true)) {
            c.set("limits.transport-per-player", TRANSPORT_PLAYER);
            c.set("limits.transport-per-chunk", TRANSPORT_CHUNK);
            c.setComments("limits.transport-per-player", java.util.List.of("Extractores, insertadores, nodos, enlaces y puentes; las tuberías cuentan como cables."));
            added = true;
        }
        if (!c.contains("limits.storage-per-player", true) && !c.contains("limits.storage-per-chunk", true)) {
            c.set("limits.storage-per-player", STORAGE_PLAYER);
            c.set("limits.storage-per-chunk", STORAGE_CHUNK);
            c.setComments("limits.storage-per-player", java.util.List.of("Cajones, barriles, cofres mejorados y las demás piezas de almacén."));
            added = true;
        }
        if (!c.contains("links.wireless-range", true)) {
            c.set("links.wireless-range", WIRELESS_RANGE);
            c.setComments("links.wireless-range", java.util.List.of("Bloques que alcanza un transmisor inalámbrico, en el mismo mundo; -1 = sin límite."));
            added = true;
        }
        if (!c.contains("links.dimensional-worlds", true)) {
            c.set("links.dimensional-worlds", "auto");
            c.setComments("links.dimensional-worlds", java.util.List.of("Mundos entre los que pasa un conector dimensional. auto = el principal, su Nether y su End.",
                    "Con otros, una lista: [world, world_nether, minas]. Ojo con los que lleven inventario aparte."));
            added = true;
        }
        if (!c.contains("indexer.max-chests", true)) {
            c.set("indexer.max-chests", INDEXER_CHESTS);
            c.setComments("indexer.max-chests", java.util.List.of("Cuántos cofres ve cada indexador; pasado el máximo, los más cercanos."));
            added = true;
        }
        if (!c.contains("orders", true)) {
            c.set("orders.enabled", true);
            c.set("orders.max-amount", ORDER_MOST);
            c.set("orders.crafts-per-second", ORDER_CRAFTS);
            c.set("orders.craft-energy", ORDER_ENERGY);
            c.set("orders.recipe-plugins", List.of());
            c.set("orders.plan-ms", ORDER_MS);
            c.set("orders.plan-steps", ORDER_STEPS);
            c.setComments("orders", java.util.Arrays.asList(null, "Los pedidos de RPGRoll-Utilities-Storage: fabricar desde una terminal. Se aplica con /rpgu reload."));
            c.setComments("orders.max-amount", java.util.List.of("Unidades de un pedido, como mucho."));
            c.setComments("orders.crafts-per-second", java.util.List.of("Lo que fabrica cada procesador por segundo, y lo que gasta en cada receta del juego (RE)."));
            c.setComments("orders.recipe-plugins", java.util.List.of("Plugins cuyas recetas de mesa también se pueden pedir, por su namespace: [miplugin]. Las del juego y las de Utilities ya valen."));
            c.setComments("orders.plan-ms", java.util.List.of("Lo que puede tardar en calcular un plan, fuera del hilo principal; pasado, dice que es demasiado."));
            added = true;
        }
        if (!c.contains("indexer.download-names", true)) {
            c.set("indexer.download-names", true);
            c.setComments("indexer.download-names", java.util.List.of(
                    "Baja de Mojang, una sola vez, los nombres del juego en español y portugués para buscar en ellos. No envía nada.",
                    "false = se busca por el nombre en inglés y por el id."));
            added = true;
        }
        return added;
    }

    private static final long WIRELESS_RANGE = 512;
    private static final int INDEXER_CHESTS = 512;
    private static final int ORDER_MOST = 10_000;
    private static final int ORDER_CRAFTS = 10;
    private static final int ORDER_ENERGY = 50;
    private static final int ORDER_MS = 2_000;
    private static final int ORDER_STEPS = 200_000;

    /** Los tipos que pueden recibir de ese. */
    private java.util.Set<String> receiverTypes(LinkType from) {
        return registry.ids().stream().filter(id -> registry.get(id).orElseThrow() instanceof LinkType l && l.role() != LinkType.Role.SEND
                && l.dimensional() == from.dimensional()).collect(java.util.stream.Collectors.toSet());
    }

    private Links.Rules linkRules() {
        return linkRules(getConfig(), key -> {
            org.bukkit.World w = Bukkit.getWorld(org.bukkit.NamespacedKey.minecraft(key));
            return w == null ? null : w.getName();
        }, getLogger()::warning);
    }

    /** @param world el nombre del mundo con esa clave de Minecraft, o null si no está */
    static Links.Rules linkRules(org.bukkit.configuration.ConfigurationSection c, java.util.function.Function<String, String> world,
                                 java.util.function.Consumer<String> warn) {
        Object range = c.get("links.wireless-range", WIRELESS_RANGE);
        if (!(range instanceof Integer || range instanceof Long) || ((Number) range).longValue() < -1) {
            warn.accept("config.yml: 'links.wireless-range: " + range + "' no es válido; se usa " + WIRELESS_RANGE + ".");
            range = WIRELESS_RANGE;
        }
        java.util.Set<String> worlds = new HashSet<>();
        Object raw = c.get("links.dimensional-worlds", "auto");
        if (raw instanceof List<?> list) {
            list.forEach(w -> worlds.add(String.valueOf(w)));
        } else {
            if (!"auto".equals(raw)) warn.accept("config.yml: 'links.dimensional-worlds: " + raw + "' no es válido (auto o una lista); se usa auto.");
            for (String key : List.of("overworld", "the_nether", "the_end")) {
                String name = world.apply(key);
                if (name != null) worlds.add(name);
            }
        }
        return new Links.Rules(((Number) range).longValue(), java.util.Set.copyOf(worlds));
    }

    private ExplosionPolicy explosionPolicy() {
        String raw = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "security.yml"))
                .getString("explosions", "immune");
        try {
            return ExplosionPolicy.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            getLogger().warning("security.yml: 'explosions: " + raw + "' no es válido (immune | break); se usa immune.");
            return ExplosionPolicy.IMMUNE;
        }
    }

    /**
     * Las recetas vanilla: la compresión y la primera mesa. Las dos quitan lo anterior antes de añadir, y el ítem de la
     * mesa se pide cada vez para que lleve el idioma actual.
     */
    static void registerRecipes(Server server, CompressionRecipes compression, Supplier<Optional<ItemStack>> table) {
        compression.register(server);
        table.get().ifPresent(t -> FirstTableRecipe.register(server, t));
    }

    /** Un ítem nuevo de la primera mesa. */
    private Optional<ItemStack> firstTable() {
        return registry.get(TableType.id(1)).map(t -> items.create(t, 1));
    }

    /**
     * {@code /rpgu reload}: config, idioma, performance, security, energy, fluidos, recetas y menús. No toca storage.yml (pide
     * reinicio).
     */
    private void reloadAll() {
        reloadConfig();
        lang.reload(locale());
        expansions.reloadTexts();
        registerMenuSkin();
        var perf = performanceConfig();
        scheduler.reconfigure(perf.getLong("max-ms-per-tick", 2) * 1_000_000L, perf.getInt("max-ops-per-tick", 500),
                thresholds(perf));
        guard.policy(explosionPolicy());
        deviceListener.rules(placementRules());
        linkRules = linkRules();
        EnergyConfig energyConfig = energyConfig();
        energy.reconfigure(energyConfig);
        scheduler.addSystemTask("energy", energyConfig.intervalTicks(), energy::cycle); // mismo nombre: la reemplaza
        // Su nombre sigue al idioma. La compresión no hace falta: su resultado registrado es solo un marcador
        firstTable().ifPresent(t -> FirstTableRecipe.register(getServer(), t));
        BlockRegistry.Reload changed = blocks.reload(); // antes que las recetas: sus entradas leen lo de esta lectura
        restartPending = changed.restartPending();
        if (!restartPending.isEmpty()) {
            getLogger().warning(lang.raw("rpgu.blocks.restart_pending", "ids", String.join(", ", restartPending)));
        }
        devices.redraw(changed.lookChanged());
        loadFluids(); // antes que las recetas, que los nombran
        recipeLoader.reload(); // después del idioma
        // Con otros fluidos u otras recetas, una máquina puede usar o dejar de usar un conducto
        for (Carry c : List.of(Carry.FLUID, Carry.EXPERIENCE)) for (Device d : index.all()) {
            grids.get(c).deactivate(d);
            if (inPlay(d) && d.state != DeviceState.PENDING) grids.get(c).activate(d);
        }
        compacting.reload();
        publishRecipes(); // al final, aunque no se pudiera leer: los nombres de las entradas pueden haber cambiado de idioma
    }

    /**
     * Quita nuestro origen y lo vuelve a registrar: así RPGRoll-Recipes marca viejo su índice (aunque ya lo hubiera
     * montado) y lo rehace al abrirse. Solo el nuestro: el de otros plugins no se toca.
     */
    private void publishRecipes() {
        ways = null;
        Bukkit.getServicesManager().unregister(RecipeSource.class, recipeSource);
        RecipeSource.register(this, recipeSource);
    }

    /** Lo que vale para un pedido: un objeto normal por su clave, y una pieza, que nunca es ingrediente, por su id; si no, null. */
    static String orderKey(RecipeItems items, ItemStack s, Function<ItemStack, String> id) {
        String key = items.keyOf(s);
        if (key == null) return id.apply(s);
        return items.clean(s, key) ? key : null;
    }

    /** Esa persona, si tiene abierta una terminal de la red de ese procesador y puede sacar de ella. */
    private Player terminalOf(java.util.UUID who, Device processor) {
        Player p = Bukkit.getPlayer(who);
        return p != null && !p.isDead() && GUIListener.getActiveGUI(p) instanceof com.sack.rpgroll.utilities.gui.DeviceGui g
                && TerminalAccess.terminal(g.device()) && terminalRights.may(p, g.device(), TerminalAccess.Right.TAKE)
                && orders.processors(g.device()).contains(processor) ? p : null;
    }

    /** Los tipos que son un procesador; ninguno si Storage no está. */
    private List<String> processors() {
        return registry.ids().stream().filter(id -> registry.get(id).filter(ProcessorType.class::isInstance).isPresent()).toList();
    }

    private void orderNote(Orders.Note n) {
        Player p = Bukkit.getPlayer(n.who());
        if (p == null) return;
        lang.send(p, "menu.orders." + n.event().name().toLowerCase(java.util.Locale.ROOT), "count", UtilitiesItems.number(n.amount()),
                "item", com.sack.rpgroll.utilities.gui.OrderGui.name(recipeItems, Stacks.BUKKIT, n.key()));
        if (n.event() == Orders.Event.DONE) p.playSound(p, "minecraft:block.note_block.chime", 0.6f, 1.2f);
    }

    /** Lo que se puede pedir con las recetas de ahora; se rehace la primera vez que hace falta tras cada recarga. */
    private Ways ways() {
        if (ways == null) {
            ways = Ways.of(recipeLoader.current(), recipeLoader.machines(), VanillaCrafting.read(Bukkit.recipeIterator(),
                    java.util.Set.copyOf(getConfig().getStringList("orders.recipe-plugins")), recipeItems::keyOf, Material::getCraftingRemainingItem));
        }
        return ways;
    }

    /** Una pieza de almacén llegó o se fue: las paredes y lo que ve cada indexador se miran otra vez. */
    private void stored(Device d) {
        if (wall == null || !(d.type instanceof StoreType)) return;
        wall.changed();
        if (netChests != null) netChests.forget();
    }

    /** Lo que compactan los cajones: lo del juego y los comprimidos. */
    private List<Compacting.Pair> compactingPairs() {
        List<Compacting.Pair> out = new java.util.ArrayList<>();
        for (var b : VanillaCompacting.read(Bukkit.recipeIterator())) {
            out.add(new Compacting.Pair(new ItemStack(b.small()), new ItemStack(b.big()), b.ratio()));
        }
        out.addAll(compression.pairs());
        return out;
    }

    /** Lo que una máquina puede poner en {@code import}. Se lee en cada carga: las de horno cambian con los datapacks. */
    private java.util.Map<String, List<UtilRecipe>> recipeImports() {
        crafting.clear(); // por lo mismo
        return java.util.Map.of("smelting", VanillaSmelting.read(Bukkit.recipeIterator()),
                "stonecutting", VanillaStonecutting.read(Bukkit.recipeIterator()),
                "brewing", Brewing.read(java.util.Arrays.stream(org.bukkit.potion.PotionType.values())
                                .map(t -> t.name().toLowerCase(java.util.Locale.ROOT)).toList(),
                        t -> getLogger().info("import: brewing no conoce la poción " + t + " de esta versión: no se hace en las máquinas.")),
                "compression", compression.recipes().stream().filter(r -> r.id().startsWith("compress_")).toList(),
                "decompression", compression.recipes().stream().filter(r -> r.id().startsWith("decompress_")).toList());
    }

    private String locale() {
        return UtilitiesLang.supported(getConfig().getString("language", "es"));
    }

    /** Una máquina registrada, como la ve un archivo de recetas. */
    private Optional<RecipesConfig.Machine> recipeMachine(String id) {
        return registry.get(id).filter(MachineType.class::isInstance).map(MachineType.class::cast)
                .map(m -> new RecipesConfig.Machine(m.tier(), m.spec().inputSlots(), m.energy().capacity(),
                        m.spec().tanks()));
    }

    /** La capacidad de la mesa ya registrada de ese nivel; la primera no usa energía. */
    private long tableCapacity(int tier) {
        return registry.get(TableType.id(tier)).map(DeviceType::energy).map(EnergySpec::capacity).orElse(0L);
    }

    /** Dónde se hace una receta: la mesa vanilla o una nuestra (su dispositivo); null si ya no existe. */
    private RecipeStation recipeStation(String id) {
        if (id.equals(UtilRecipe.CRAFTING)) {
            return RecipeStation.vanilla(RecipeStation.CRAFTING, Material.CRAFTING_TABLE);
        }
        return registry.get(id).map(t -> new RecipeStation("utilities_" + id, UtilitiesItems.typeName(lang, id),
                items.create(t, 1))).orElse(null);
    }

    /**
     * Abre RPGRoll-Recipes filtrado por nuestras recetas. El texto es del jugador: va solo tras el prefijo fijo y el
     * comando corre como él, con sus permisos. Falso si el visor no está activo o no puede usarlo.
     */
    boolean openInRecipes(Player p, String text) {
        if (!Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Recipes") || !p.hasPermission("rpgrollrecipes.use")) {
            return false;
        }
        Bukkit.dispatchCommand(p, ("rpgroll-recipes:recetas buscar @rpgroll-utilities " + text).trim());
        return true;
    }

    /** El id de un ítem de RPGRoll, o el material del juego. */
    private String itemKey(ItemStack s) {
        String key = recipeItems.keyOf(s);
        return key == null ? s.getType().name() : key;
    }

    /** Lo mismo desde {@code /rpgu recipes} y desde el menú: RPGRoll-Recipes si puede, y si no, el visor básico. */
    private void openRecipes(Player p, String text, ChatPromptManager prompts) {
        if (!openInRecipes(p, text)) {
            new RecipeViewerMenu(p, lang, () -> recipeLoader.current(), recipeItems, this::stationIcon, fluidIcons::notes, prompts,
                    s -> gameNames.text(s, p.locale()), text).open();
        }
    }

    /** El ítem de la mesa de una estación nuestra; null si su tipo ya no existe. */
    private ItemStack stationIcon(String id) {
        return registry.get(id).map(t -> items.create(t, 1)).orElse(null);
    }

    /** Lo que {@code /rpgu} necesita del plugin. */
    private RpguAdminCommands.Host adminHost() {
        return new RpguAdminCommands.Host() {
            @Override public void reload() { reloadAll(); }

            @Override public boolean toggleDebug() {
                debug = !debug;
                getLogger().setLevel(debug ? Level.FINE : null);
                return debug;
            }

            @Override public java.util.Map<String, String> modules() {
                java.util.Map<String, java.util.List<String>> byPlugin = new java.util.TreeMap<>();
                registry.owners().forEach((id, pl) -> byPlugin.computeIfAbsent(pl.getName(), k -> new java.util.ArrayList<>()).add(id));
                java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
                byPlugin.forEach((name, ids) -> {
                    var pl = Bukkit.getPluginManager().getPlugin(name);
                    out.put(name, lang.raw("rpgu.modules.info", "version", pl == null ? "?" : pl.getPluginMeta().getVersion(),
                            "types", String.join(", ", ids)));
                });
                return out;
            }

            @Override public java.util.Map<String, Boolean> integrations() {
                java.util.Map<String, Boolean> out = new java.util.LinkedHashMap<>();
                getPluginMeta().getPluginSoftDependencies()
                        .forEach(n -> out.put(n, Bukkit.getPluginManager().isPluginEnabled(n)));
                return out;
            }

            @Override public List<String> validate() {
                return validateConfigs();
            }

            @Override public List<String> validateBlocks() {
                return UtilitiesPlugin.this.validateBlocks();
            }

            @Override public List<String> blockProblems() {
                return blocks.problems().stream().map(UtilitiesPlugin.this::blockProblem).toList();
            }

            @Override public List<String> restartPending() {
                return restartPending;
            }

            @Override public List<String> validateRecipes() {
                return UtilitiesPlugin.this.validateRecipes();
            }

            @Override public void openAdminMenu(org.bukkit.entity.Player p) {
                new com.sack.rpgroll.utilities.gui.MainMenu(p, lang, registry).open();
            }
        };
    }

    private List<String> validateConfigs() {
        List<String> out = new java.util.ArrayList<>();
        String lg = getConfig().getString("language", "es");
        if (!List.of("es", "en", "pt_BR").contains(lg)) {
            out.add(lang.raw("rpgu.validate.language", "value", lg));
        }
        String ex = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "security.yml"))
                .getString("explosions", "immune");
        if (!List.of("immune", "break").contains(ex.trim().toLowerCase(java.util.Locale.ROOT))) {
            out.add(lang.raw("rpgu.validate.explosions", "value", ex));
        }
        String st = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "storage.yml")).getString("type", "sqlite");
        if (!List.of("sqlite", "mysql").contains(st.toLowerCase(java.util.Locale.ROOT))) {
            out.add(lang.raw("rpgu.validate.storage", "value", st));
        }
        var perf = performanceConfig();
        var th = thresholds(perf);
        if (perf.getLong("max-ms-per-tick", 2) <= 0 || perf.getInt("max-ops-per-tick", 500) <= 0
                || !(th.reducedFx() < th.slow() && th.slow() < th.pause())) {
            out.add(lang.raw("rpgu.validate.performance"));
        }
        EnergyConfig.load(YamlConfiguration.loadConfiguration(new File(getDataFolder(), "energy.yml"))).problems()
                .forEach(k -> out.add(lang.raw("rpgu.validate.energy", "key", k)));
        readFluids().ifPresentOrElse(c -> c.problems().forEach(k -> out.add(lang.raw("rpgu.validate.fluids", "key", k))),
                () -> out.add(lang.raw("rpgu.validate.fluids", "key", "YAML")));
        out.addAll(validateRecipes());
        out.addAll(validateBlocks());
        for (String id : registry.ids()) {
            String key = "device." + id + ".name";
            if (lang.raw(key).equals(key)) {
                out.add(lang.raw("rpgu.validate.lang_missing", "key", key));
            }
        }
        return out;
    }

    /** Máquinas con menos ranuras o depósitos que antes y algo dentro de los que sobran: se avisa, no se borra nada. */
    private void warnHiddenContent() {
        var repo = new DeviceRepository(database);
        for (String id : registry.ids()) {
            if (!(registry.get(id).orElse(null) instanceof WorkMachine m)) continue;
            repo.countHiddenFluids(id, m.hiddenTanks()).thenAccept(n -> {
                if (n > 0) getLogger().warning(lang.raw("rpgu.blocks.hidden_fluids", "type", id, "count", n));
            });
            if (m.hiddenSlots().isEmpty()) continue;
            repo.countHidden(id, m.inputSlots(), m.outputSlots()).thenAccept(n -> {
                if (n > 0) getLogger().warning(lang.raw("rpgu.blocks.hidden_content", "type", id, "count", n));
            });
        }
    }

    /** Los problemas de las carpetas blocks/ tal como están ahora, sin aplicar nada. */
    private List<String> validateBlocks() {
        return blocks.check().stream().map(this::blockProblem).toList();
    }

    private String blockProblem(com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem p) {
        return lang.raw("rpgu.validate.block." + p.reason(), "file", p.file(), "id", p.recipe());
    }

    /** Los problemas de los archivos de recetas tal como están ahora, sin tocar el registro. */
    private List<String> validateRecipes() {
        return recipeLoader.check().stream()
                .map(p -> lang.raw("rpgu.validate.recipe." + p.reason(), "file", p.file(), "recipe", p.recipe())).toList();
    }

    /** Lee {@code menus.pack} y lo registra, y si hay destellos; también para el recargo de la config. */
    public void registerMenuSkin() {
        pipeFx = getConfig().getBoolean("effects.pipes", true);
        keepLost = Math.clamp(getConfig().getInt("disks.keep-lost-days", 30), 1, 3_650);
        orderRules = new Orders.Rules(getConfig().getBoolean("orders.enabled", true), Math.clamp(getConfig().getInt("orders.crafts-per-second", ORDER_CRAFTS), 1, 1_000),
                Math.clamp(getConfig().getInt("orders.craft-energy", ORDER_ENERGY), 0, 100_000));
        orderLimits = new Asks.Limits(Math.clamp(getConfig().getInt("orders.plan-steps", ORDER_STEPS), 100, 10_000_000),
                Math.clamp(getConfig().getInt("orders.plan-ms", ORDER_MS), 50, 30_000) * 1_000_000L);
        orderMost = Math.clamp(getConfig().getInt("orders.max-amount", ORDER_MOST), 1, 1_000_000);
        indexerMax = Math.clamp(getConfig().getInt("indexer.max-chests", INDEXER_CHESTS), 1, 4_096);
        MenuSkin.register(com.sack.rpgroll.utilities.gui.MainMenu.MODULE,
                MenuSkin.of(getConfig().getString("menus.pack", ""), JAR_MENUS, embeddedPack));
    }

    /** Pack de los fondos del jar (resourcepack/, namespace rpgroll_utilities). */
    static final String JAR_MENUS = "rpgroll_utilities:menus";

    /** Otro jugador lo está viendo: que vea lo que acaba de cambiar. */
    private void showChest(com.sack.rpgroll.utilities.device.Device d) {
        for (var p : Bukkit.getOnlinePlayers()) {
            if (GUIListener.getActiveGUI(p) instanceof ChestMenu m && m.device() == d) {
                m.refresh();
            }
        }
    }

    /** Cierra los menús abiertos de un dispositivo (lo llama DeviceService al romperlo). Hilo principal. */
    private void closeMenusOf(com.sack.rpgroll.utilities.device.Device d) {
        for (var p : Bukkit.getOnlinePlayers()) {
            var gui = GUIListener.getActiveGUI(p);
            if (gui instanceof DeviceGui g && g.device() == d) {
                gui.close();
            }
        }
    }

    /**
     * El servidor terminó de cargar: todos los plugins habilitaron (tipos de las expansiones y mundos de otros
     * plugins incluidos). Los chunks ya cargados no lanzan ChunkLoadEvent, así que se recorren aquí. Que el diario los
     * adelante no importa: el claim de la carga y el REVERT de una rotura terminan en el mismo sitio.
     */
    @EventHandler
    public void onServerLoad(ServerLoadEvent e) {
        devices.onServerLoaded(Bukkit.getWorlds());
        journal.reconcileAll(main);
        // Ya están los tipos de las expansiones. Registrar el origen marca viejo el índice de RPGRoll-Recipes aunque ya
        // lo hubiera montado; /reload vuelve aquí y publishRecipes no lo duplica.
        expansions.serverLoaded();
        warnHiddenContent();
    }

    /** Recargar los datapacks ({@code /minecraft:reload}) borra las recetas de los plugins. */
    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent e) {
        if (compression != null) { // null si el arranque se quedó a medias
            registerRecipes(getServer(), compression, this::firstTable);
            compacting.reload();
        }
        if (recipeSource != null) { // las máquinas importan las de horno, que pueden haber cambiado
            recipeLoader.reload();
            publishRecipes();
        }
    }

    /**
     * Al cerrar el menú de un dispositivo (o el de acceso, que se abre desde él) se guarda ya lo que se movió.
     * LOWEST: antes de que GUIListener (NORMAL) dé el menú por cerrado.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onMenuClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof org.bukkit.entity.Player p
                && GUIListener.getActiveGUI(p) instanceof com.sack.rpgroll.gui.InventoryGUI gui
                && gui.getInventory().equals(e.getInventory())) {
            saveMenuDevice(gui);
        }
    }

    /** Salir con el menú abierto: también se guarda ya (por si el cierre no llega a lanzarse). */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        saveMenuDevice(GUIListener.getActiveGUI(e.getPlayer()));
    }

    private void saveMenuDevice(Object gui) {
        if (gui instanceof DeviceGui g) {
            devices.saveNow(g.device());
        }
    }

    /** Una expansión que se apaga deja de aportar tipos, secciones, textos y recetas. */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent e) {
        if (registry != null) {
            registry.unregisterAll(e.getPlugin());
        }
        if (recipeLoader != null) {
            expansions.remove(e.getPlugin());
        }
        if (blocks != null) {
            blocks.remove(e.getPlugin());
        }
    }

    private final class ApiImpl implements UtilitiesApi {
        @Override public void registerDevice(Plugin owner, DeviceType type) {
            registry.register(owner, type);
            devices.onTypeRegistered(Bukkit.getWorlds()); // registro tardío: sus chunks ya cargados no volverán a cargar
        }
        @Override public void registerMachine(Plugin owner, MachineSpec spec) {
            registerDevice(owner, machineTypes.apply(spec, () -> BlockLook.of(spec.id())));
        }
        @Override public void registerBlocks(Plugin owner) {
            File folder = new File(owner.getDataFolder(), "blocks");
            // Las mesas de la base no pueden faltar: sin la de nivel 1 no se fabrica nada.
            Set<String> required = owner == UtilitiesPlugin.this ? BlockFile.TABLES.keySet() : Set.of();
            for (BlockDef d : blocks.register(owner, folder, JarResources.of(owner),
                    owner.getConfig().getConfigurationSection("blocks"), required)) {
                try {
                    if (d.type().equals("wireless")) {
                        newItem.accept(d.id(), () -> wireless.create(d.id()));
                        wirelessTypes.add(d.id());
                    } else if (BlockFile.ITEMS.contains(d.type())) {
                        newItem.accept(d.id(), () -> diskItems.blank(d.id()));
                        diskBytes.put(d.id(), d.numbers().get("bytes"));
                    } else registerDevice(owner, blockTypes.apply(d, () -> blocks.look(d.id()).orElseGet(() -> BlockLook.of(d.id()))));
                } catch (IllegalArgumentException ex) { // otro tipo (de la base o de código) ya usa ese id
                    getLogger().severe(blocks.file(d.id()) + ": " + ex.getMessage() + "; el bloque se omite.");
                    continue;
                }
                expansions.recipes(owner, blocks.file(d.id()), blocks.recipes(d.id()));
            }
        }
        @Override public void registerRecipes(Plugin owner, File file) {
            Path folder = owner.getDataFolder().toPath().toAbsolutePath(), path = file.toPath().toAbsolutePath();
            if (path.startsWith(folder)) stockFiles(owner).sync(folder.relativize(path).toString().replace('\\', '/'));
            expansions.recipes(owner, file);
        }
        @Override public void registerTexts(Plugin owner, ExpansionTexts texts) { expansions.texts(owner, texts); }
        @Override public CompletableFuture<Void> registerMigrations(ModuleMigrations m) { return database.migrate(m); }
        @Override public void registerMenuSection(Plugin owner, MenuSection s) { registry.registerSection(owner, s); }
        @Override public Optional<DeviceType> type(String id) { return registry.get(id); }
        @Override public Optional<ItemStack> createItem(String id, int amount) {
            return registry.get(id).map(t -> items.create(t, amount));
        }
        @Override public Optional<String> idOf(ItemStack item) { return items.idOf(item); }
        @Override public Optional<DeviceView> deviceAt(Block block) { return index.at(BlockPos.of(block)).map(d -> d); }
        @Override public UtilitiesStorage storage() { return storage; }
        @Override public void registerItem(Plugin owner, String id, Supplier<ItemStack> factory) { newItem.accept(id, factory); }
        @Override public boolean trusts(UUID owner, UUID who) { return trust.isTrusted(owner, who); }
        @Override public int push(DeviceView device) { return device.type() instanceof WorkMachine ? pusher.push(device) : pusher.pushAll(device); }
        @Override public Optional<String> fluidOf(Material block) {
            return fluidsConfig.fluids().values().stream().filter(f -> f.block() == block).map(com.sack.rpgroll.utilities.fluid.FluidDef::id).findFirst();
        }
        @Override public Optional<String> fluidIn(ItemStack bucket) {
            return Optional.ofNullable(com.sack.rpgroll.utilities.fluid.Buckets.fluidOf(bucket, fluidsConfig, recipeItems)).map(com.sack.rpgroll.utilities.fluid.FluidDef::id);
        }
        @Override public com.sack.rpgroll.utilities.recipe.MachineRecipes machineRecipes() { return recipeLoader.machines(); }
        @Override public RecipeItems recipeItems() { return recipeItems; }
        @Override public ChestStore chests() { return chests; }
        @Override public String fluidName(String fluid, String locale) {
            return fluidsConfig.get(fluid) == null ? fluid : fluidsConfig.get(fluid).name(locale);
        }

        private final UtilitiesStorage storage = new UtilitiesStorage() {
            @Override public Dialect dialect() { return database.dialect(); }
            @Override public <T> CompletableFuture<T> transaction(SqlWork<T> work) { return database.transaction(work); }
            @Override public void companion(Plugin owner, Companion c) { devices.companion(owner, c); }
            @Override public void moved(DeviceView device) { devices.moved((com.sack.rpgroll.utilities.device.Device) device); }
            @Override public void flush() { devices.flushMoves(); }
        };
    }

    private Database openDatabase(YamlConfiguration storage) throws SQLException {
        // Las migraciones de las expansiones no entran aquí: llegan después, por Database.migrate.
        var migrations = List.<com.sack.rpgroll.utilities.storage.ModuleMigrations>of(new CoreMigrations(),
                new EnergyMigrations());
        if ("mysql".equalsIgnoreCase(storage.getString("type", "sqlite"))) {
            String url = Database.mysqlUrl(storage.getString("mysql.host", "localhost"),
                    storage.getInt("mysql.port", 3306), storage.getString("mysql.database", "rpgrollutilities"));
            return Database.open(Dialect.MYSQL, url, storage.getString("mysql.user", "root"),
                    storage.getString("mysql.password", ""), getLogger(), migrations);
        }
        File file = new File(getDataFolder(), storage.getString("sqlite.file", "data.db"));
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + file.getAbsolutePath(), "", "", getLogger(), migrations);
    }

    @Override
    public void onDisable() {
        // Cada paso aislado: un fallo no impide los siguientes, y todo tolera un arranque a medias (nulls).
        // Los menús van primero: lo que se movió en ellos entra en el volcado y después ya no se puede mover nada.
        step("menús abiertos", () -> closeMenus(Bukkit.getOnlinePlayers(), getLogger()));
        step("planos", () -> {
            if (ghost != null) ghost.clear();
        });
        step("frentes de los cajones", fronts::stop);
        step("lo movido a mano y las papeleras", () -> {
            if (saves != null) saves.record();
            if (trashLog != null) trashLog.minute();
        });
        step("cofres lejanos", () -> {
            if (farFetch != null) farFetch.stop();
            if (farChests != null) farChests.stop();
        });
        step("entregas en vuelo", () -> {
            if (main != null) {
                main.drain();
            }
        });
        // Único sitio donde se bloquea el hilo principal: volcar lo sucio antes de cerrar la base (tope de 10 s).
        step("volcado final", () -> {
            if (flusher == null || database == null || main == null) {
                return;
            }
            var done = flusher.flush(); // también la carga de los ítems (mismo volcado)
            main.drainAtShutdown(() -> database.submit(c -> null), 10_000, 1); // 1 vuelta: tope total de 10 s
            String aviso = "El volcado final no se confirmó; lo sucio puede perderse.";
            if (!done.isDone()) {
                getLogger().warning(aviso + " Tiempo agotado (10 s).");
            } else if (done.isCompletedExceptionally()) {
                try {
                    done.join();
                } catch (RuntimeException e) {
                    getLogger().log(Level.WARNING, aviso, e);
                }
            }
        });
        step("recetas", () -> {
            if (compression != null) {
                compression.unregister(getServer());
            }
        });
        step("primera mesa", () -> FirstTableRecipe.unregister(getServer()));
        // La base va la última: lo anterior puede haber dejado trabajo en su hilo.
        step("base de datos", () -> {
            if (database != null) {
                database.close();
            }
        });
    }

    /**
     * Cierra los menús de Utilities que haya abiertos. Sus iconos son ítems de verdad: sin el plugin nadie cancela los
     * clics, o siguen llegando a un menú cuyo dispositivo ya no se guarda. Los de otros plugins no se tocan.
     */
    static void closeMenus(Iterable<? extends Player> players, Logger log) {
        for (Player p : players) {
            try {
                InventoryGUI gui = GUIListener.getActiveGUI(p);
                if (gui != null && gui.getClass().getName().startsWith("com.sack.rpgroll.utilities.")) {
                    p.closeInventory();
                }
            } catch (Throwable e) { // uno que falla no deja abiertos los demás
                log.log(Level.SEVERE, "Al cerrar el menú de " + p.getName(), e);
            }
        }
    }

    /** Los cofres del juego que usan las tuberías, con lo que una caída pudo dejar distinto. */
    private void chests(DeviceService devices, AuditLog audit, ChestArms arms) {
        ChestRepository repo = new ChestRepository(database);
        java.util.Set<com.sack.rpgroll.utilities.device.ChunkKey> known = null;
        try {
            known = repo.chunks().join();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "No se pudo leer u_chest; se preguntará a la base al cargar cada chunk.", e);
        }
        chests = new ChestStore(new BukkitChestWorld(), repo, Stacks.BUKKIT, main, devices::flushMoves, audit, System::currentTimeMillis, known);
        devices.chests(chests);
        getServer().getPluginManager().registerEvents(new ChestListener(chests, lang, arms), this);
        if (BukkitChestWorld.CUSTOM_CHESTS) {
            stores = new StoreContainers(index, (p, d) -> DeviceListener.allowed(p, d, trust, true, "rpgutilities.machine.use"),
                    getServer().getPluginManager()::callEvent);
            stores.register(this);
            getServer().getPluginManager().registerEvents(new com.sack.rpgroll.utilities.chest.CustomChestListener(chests, arms), this);
        }
        for (var w : Bukkit.getWorlds()) for (var c : w.getLoadedChunks()) chests.onChunk(ChestListener.key(c), false);
        long keep = Math.max(5, YamlConfiguration.loadConfiguration(new File(getDataFolder(), "storage.yml"))
                .getLong("chest-history-minutes", 20)) * 60_000L;
        scheduler.addSystemTask("chests", 20, now -> chests.second());
        chests.keep(keep);
        scheduler.addSystemTask("chests-old", 12_000, now -> chests.clean());
    }

    /** Lo que cada indexador recuerda de los cofres sin cargar. Antes de cargar el primer dispositivo. */
    private void farChests() {
        FarRepository repo = new FarRepository(database, Stacks.BUKKIT);
        try {
            farChests = new FarChests(repo, repo.links().join(), netChests, chests, Stacks.BUKKIT, ItemStack::asOne,
                    k -> Bukkit.getWorld(k.world()) != null && Bukkit.getWorld(k.world()).isChunkLoaded(k.cx(), k.cz()), main, System::currentTimeMillis);
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "No se pudo leer u_index_link; los indexadores solo enseñan los cofres cargados hasta reiniciar.", e);
            return;
        }
        chests.leaving(farChests::onUnload, farChests::onBoxUnload);
        getServer().getPluginManager().registerEvents(new IndexerListener(farChests), this);
    }

    private void step(String what, Runnable r) {
        try {
            r.run();
        } catch (Throwable e) {
            getLogger().log(Level.SEVERE, "Al apagar (" + what + ")", e);
        }
    }

    public LangManager lang() {
        return lang;
    }

    public Database database() {
        return database;
    }

    public MainQueue main() {
        return main;
    }
}
