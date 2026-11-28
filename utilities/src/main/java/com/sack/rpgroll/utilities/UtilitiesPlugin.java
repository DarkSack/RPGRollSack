package com.sack.rpgroll.utilities;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.utilities.command.RpguAdminCommands;
import com.sack.rpgroll.utilities.command.RpguCommand;
import com.sack.rpgroll.utilities.debug.DebugBufferType;
import com.sack.rpgroll.utilities.storage.Backups;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.MenuSection;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkMarkers;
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
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.storage.ModuleMigrations;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.gui.AccessMenu;
import com.sack.rpgroll.utilities.gui.AdminDevicesMenu;
import com.sack.rpgroll.utilities.gui.DeviceMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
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
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.List;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/** RPGRoll-Utilities: dispositivos y utilidades. */
public class UtilitiesPlugin extends JavaPlugin implements Listener {

    private LangManager lang;
    private MainQueue main;
    private Database database;
    private UtilitiesRegistry registry;
    private UtilitiesItems items;
    private final ChunkIndex index = new ChunkIndex();
    private TrustRepository trust;
    private Journal journal;
    private Flusher flusher;
    private UtilitiesScheduler scheduler;
    private DeviceGuardListener guard;
    private DeviceListener deviceListener;
    private DeviceService devices;
    private boolean debug;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!libOk()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        main = new MainQueue(getLogger());
        Bukkit.getScheduler().runTaskTimer(this, main::drain, 1L, 1L);
        saveDefaultConfig();
        for (String file : List.of("storage.yml", "performance.yml", "security.yml", "command-words.yml")) {
            if (!new File(getDataFolder(), file).exists()) {
                saveResource(file, false);
            }
        }
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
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
            registry.register(this, new DebugBufferType()); // herramienta de diagnóstico, solo si el admin la pide
        }
        items = new UtilitiesItems(lang);
        journal = new Journal(database, getLogger());
        AuditLog audit = new AuditLog(database);
        var perf = performanceConfig();
        scheduler = new UtilitiesScheduler(System::nanoTime, () -> Bukkit.getWorlds().get(0).getGameTime(),
                Bukkit::getAverageTickTime, perf.getLong("max-ms-per-tick", 2) * 1_000_000L,
                perf.getInt("max-ops-per-tick", 500), audit, thresholds(perf));
        Bukkit.getScheduler().runTaskTimer(this, scheduler, 1L, 1L);
        DeviceService devices = new DeviceService(database, new DeviceRepository(database), journal,
                audit, index, new ChunkMarkers(), new DeviceDisplays(Bukkit::getWorld), items,
                registry, Stacks.BUKKIT, main, scheduler, Bukkit::getWorld,
                Bukkit.getPluginManager()::callEvent, this::closeMenusOf);
        devices.notifier((pl, key) -> lang.send(pl, key));
        this.devices = devices;
        var prompts = new ChatPromptManager(this, lang);
        getServer().getPluginManager().registerEvents(prompts, this);
        // La única sección del núcleo en la fase 1: administrar dispositivos, solo para admins.
        registry.registerSection(this, new MenuSection("admin", 900,
                new ItemBuilder(Material.COMMAND_BLOCK).setName(lang.component("menu.main.admin_name"))
                        .setLore(lang.component("menu.main.admin_lore")).build(),
                "rpgutilities.admin", p -> new AdminDevicesMenu(p, lang, index, prompts, scheduler, audit, devices,
                        main, () -> new com.sack.rpgroll.utilities.gui.MainMenu(p, lang, registry).open()).open()));
        flusher = new Flusher(index, devices);
        long flushTicks = Math.max(1, YamlConfiguration.loadConfiguration(new File(getDataFolder(), "storage.yml"))
                .getLong("flush-seconds", 30)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, flusher, flushTicks, flushTicks);
        devices.registerJournalHandlers(journal);
        deviceListener = new DeviceListener(devices, index, items, registry, placementRules(), trust, lang,
                (p, d) -> new DeviceMenu(p, d, lang, index, trust, main,
                        (pl, dev) -> DeviceListener.allowed(pl, dev, trust, true, "rpgutilities.machine.use")).open(),
                Bukkit.getPluginManager()::callEvent);
        getServer().getPluginManager().registerEvents(deviceListener, this);
        guard = new DeviceGuardListener(index, devices, explosionPolicy());
        getServer().getPluginManager().registerEvents(guard, this);
        var repo = new DeviceRepository(database);
        var rpgu = new RpguCommand(lang, repo, trust, main, p -> new com.sack.rpgroll.utilities.gui.MainMenu(p, lang, registry).open(),
                new RpguAdminCommands(lang, getDataFolder().toPath(), database, repo, index, devices, audit, items,
                        registry, scheduler, main, adminHost()));
        BrigadierCommands.register(this, "rpgutilities", lang.raw("command.description"), List.of("rpgu"), rpgu, rpgu,
                "rpgutilities.use");
        // /dar utilities:<id>
        Things.give(this, "utilities", registry::ids, id -> registry.get(id).map(t -> items.create(t, 1)));
        getServer().getServicesManager().register(UtilitiesApi.class, new ApiImpl(), this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(this, this);
        // Los chunks ya cargados y el diario esperan a ServerLoadEvent: entonces ya registraron sus tipos todas las
        // expansiones (antes, sus dispositivos se tomarían por desconocidos y se dejarían sin activar).
    }

    private YamlConfiguration performanceConfig() {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), "performance.yml"));
    }

    private static DegradeLevel.Thresholds thresholds(YamlConfiguration perf) {
        return new DegradeLevel.Thresholds(perf.getDouble("degrade.reduced-fx-mspt", 40),
                perf.getDouble("degrade.slow-mspt", 45), perf.getDouble("degrade.pause-mspt", 48));
    }

    private PlacementRules placementRules() {
        return new PlacementRules(getConfig().getInt("limits.per-player", 50),
                getConfig().getInt("limits.per-chunk", 16), new HashSet<>(getConfig().getStringList("disabled-worlds")));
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

    /** {@code /rpgu reload}: config, idioma, performance, security y menús. No toca storage.yml (pide reinicio). */
    private void reloadAll() {
        reloadConfig();
        lang.reload(getConfig().getString("language", "es"));
        registerMenuSkin();
        var perf = performanceConfig();
        scheduler.reconfigure(perf.getLong("max-ms-per-tick", 2) * 1_000_000L, perf.getInt("max-ops-per-tick", 500),
                thresholds(perf));
        guard.policy(explosionPolicy());
        deviceListener.rules(placementRules());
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
        for (String id : registry.ids()) {
            String key = "device." + id + ".name";
            if (lang.raw(key).equals(key)) {
                out.add(lang.raw("rpgu.validate.lang_missing", "key", key));
            }
        }
        return out;
    }

    /** Lee {@code menus.pack} y lo registra; también para el recargo de la config. */
    public void registerMenuSkin() {
        MenuSkin.register(com.sack.rpgroll.utilities.gui.MainMenu.MODULE,
                MenuSkin.from(getConfig().getConfigurationSection("menus")));
    }

    /** Cierra los menús abiertos de un dispositivo (lo llama DeviceService al romperlo). Hilo principal. */
    private void closeMenusOf(com.sack.rpgroll.utilities.device.Device d) {
        for (var p : Bukkit.getOnlinePlayers()) {
            var gui = GUIListener.getActiveGUI(p);
            if (gui instanceof DeviceMenu m && m.device() == d || gui instanceof AccessMenu a && a.device() == d) {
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
        if (gui instanceof DeviceMenu m) {
            devices.saveNow(m.device());
        } else if (gui instanceof AccessMenu a) {
            devices.saveNow(a.device());
        }
    }

    /** Una expansión que se apaga deja de aportar tipos y secciones. */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent e) {
        if (registry != null) {
            registry.unregisterAll(e.getPlugin());
        }
    }

    private final class ApiImpl implements UtilitiesApi {
        @Override public void registerDevice(Plugin owner, DeviceType type) {
            registry.register(owner, type);
            devices.onTypeRegistered(Bukkit.getWorlds()); // registro tardío: sus chunks ya cargados no volverán a cargar
        }
        @Override public CompletableFuture<Void> registerMigrations(ModuleMigrations m) { return database.migrate(m); }
        @Override public void registerMenuSection(Plugin owner, MenuSection s) { registry.registerSection(owner, s); }
        @Override public Optional<DeviceType> type(String id) { return registry.get(id); }
        @Override public Optional<ItemStack> createItem(String id, int amount) {
            return registry.get(id).map(t -> items.create(t, amount));
        }
        @Override public Optional<String> idOf(ItemStack item) { return items.idOf(item); }
        @Override public Optional<DeviceView> deviceAt(Block block) { return index.at(BlockPos.of(block)).map(d -> d); }
    }

    private Database openDatabase(YamlConfiguration storage) throws SQLException {
        // Las migraciones de las expansiones no entran aquí: llegan después, por Database.migrate.
        var migrations = List.<com.sack.rpgroll.utilities.storage.ModuleMigrations>of(new CoreMigrations());
        if ("mysql".equalsIgnoreCase(storage.getString("type", "sqlite"))) {
            String url = Database.mysqlUrl(storage.getString("mysql.host", "localhost"),
                    storage.getInt("mysql.port", 3306), storage.getString("mysql.database", "rpgrollutilities"));
            return Database.open(Dialect.MYSQL, url, storage.getString("mysql.user", "root"),
                    storage.getString("mysql.password", ""), getLogger(), migrations);
        }
        File file = new File(getDataFolder(), storage.getString("sqlite.file", "data.db"));
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + file.getAbsolutePath(), "", "", getLogger(), migrations);
    }

    /** Utilities necesita RPGRoll-Lib 1.1.13 o más. */
    private boolean libOk() {
        var lib = getServer().getPluginManager().getPlugin("RPGRoll-Lib");
        String v = lib == null ? "?" : lib.getPluginMeta().getVersion();
        String[] p = v.split("[.-]");
        int[] min = {1, 1, 13};
        for (int i = 0; i < 3; i++) {
            int n;
            try {
                n = i < p.length ? Integer.parseInt(p[i]) : 0;
            } catch (NumberFormatException e) {
                n = 0;
            }
            if (n != min[i]) {
                if (n > min[i]) {
                    return true;
                }
                getLogger().severe("RPGRoll-Utilities necesita RPGRoll-Lib 1.1.13 o más; hay " + v
                        + ". Se desactiva.");
                return false;
            }
        }
        return true;
    }

    @Override
    public void onDisable() {
        // Cada paso aislado: un fallo no impide los siguientes, y todo tolera un arranque a medias (nulls).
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
            var done = flusher.flush();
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
        // La base va la última: lo anterior puede haber dejado trabajo en su hilo.
        step("base de datos", () -> {
            if (database != null) {
                database.close();
            }
        });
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
