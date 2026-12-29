package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.gui.ChestPick;
import com.sack.rpgroll.vehicles.staff.Machinist;
import com.sack.rpgroll.vehicles.staff.Operator;
import com.sack.rpgroll.vehicles.vehicle.Attendant;
import com.sack.rpgroll.vehicles.vehicle.Autopilot;
import com.sack.rpgroll.vehicles.gui.Menus;
import com.sack.rpgroll.vehicles.gui.PanelMenu;
import com.sack.rpgroll.vehicles.gui.VehicleMenu;
import com.sack.rpgroll.vehicles.store.VehicleMigrations;
import com.sack.rpgroll.vehicles.store.VehicleStore;
import com.sack.rpgroll.vehicles.vehicle.Roller;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.vehicles.vehicle.VehicleItems;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/** RPGRoll-Vehicles: vehículos que se conducen y pican, sobre la energía, las máquinas y la base de datos de RPGRoll-Utilities. */
public final class VehiclesPlugin extends JavaPlugin {
    private static final String BASE = "RPGRoll-Utilities";
    /** Los textos de lang/, y por delante el nombre y la descripción que traiga el archivo de un vehículo o de un módulo. */
    private static final class Texts extends LangManager implements ExpansionTexts {
        private static final java.util.regex.Pattern OWN = java.util.regex.Pattern.compile("device\\.([a-z0-9_]+\\.(?:name|lore))");
        private final Catalog catalog;
        private String locale = "es";

        private Texts(Plugin plugin, Catalog catalog) {
            super(plugin, List.of("es", "en", "pt_BR"), "es");
            this.catalog = catalog;
        }

        @Override public void reload(String locale) {
            this.locale = locale;
            super.reload(locale);
        }

        @Override public String raw(String key, Object... pairs) {
            var own = OWN.matcher(key);
            String text = own.matches() ? catalog.text(own.group(1), locale) : null;
            return text != null ? text : super.raw(key, pairs);
        }
    }

    private UtilitiesApi api;
    private VehicleService service;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG, LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Plugin base = getServer().getPluginManager().getPlugin(BASE);
        api = getServer().getServicesManager().load(UtilitiesApi.class);
        if (api == null || base == null || !enough(base.getPluginMeta().getVersion())) {
            getLogger().severe(getName() + " necesita " + BASE + " 1.2.0 o posterior activo; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        copyFiles();
        Catalog catalog = files();
        catalog.problems().forEach(p -> getLogger().warning("Se omite " + p));

        boolean pack = ModuleAssetSync.registerEmbeddedPack(this);
        if (pack) getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        MenuSkin.register(VehicleMenu.MODULE, MenuSkin.of(getConfig().getString("menus.pack", ""), "rpgroll_vehicles:menus", pack));

        Texts texts = new Texts(this, catalog);
        api.registerTexts(this, texts);
        VehicleItems items = new VehicleItems(texts, catalog);
        try {
            register(catalog, items);
            // Las tablas y los vehículos se leen antes de seguir: sin ellos no se sabe qué ítem es una copia.
            service = api.registerMigrations(new VehicleMigrations())
                    .thenCompose(ok -> VehicleStore.load(api.storage(), System::currentTimeMillis))
                    .thenApply(l -> new VehicleService(api, catalog, l, deny(), getConfig().getInt("digging.per-vehicle", 2),
                            getConfig().getInt("digging.per-server", 8), (p, v) -> hud(api, texts, p, v), texts, getLogger())).join();
        } catch (RuntimeException e) {
            getLogger().log(java.util.logging.Level.SEVERE, "No se pudieron cargar los vehículos; " + getName() + " se desactiva.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        api.registerDevice(this, new DockType(api, () -> service, getConfig().getLong("dock.capacity", 20_000), getConfig().getLong("dock.transfer", 200)));
        Roller roller = new Roller(texts);
        api.registerItem(this, Roller.ID, roller::fresh);
        api.registerRecipes(this, new File(getDataFolder(), "recipes.yml"));
        api.storage().companion(this, service.store());

        BiPredicate<Player, Vehicle> access = (p, v) -> v.owner.equals(p.getUniqueId()) || api.trusts(v.owner, p.getUniqueId()) || p.hasPermission("rpgvehicles.admin");
        service.arms().access(access);
        int craft = getConfig().getInt("asphalt.craft", 8);
        if (craft > 0) { // la mesa de Utilities no puede dar un bloque del juego
            var hand = new org.bukkit.inventory.ShapelessRecipe(new org.bukkit.NamespacedKey(this, "asphalt"), new org.bukkit.inventory.ItemStack(Material.PETRIFIED_OAK_SLAB, Math.min(64, craft)));
            getServer().addRecipe(hand.addIngredient(4, Material.GRAVEL).addIngredient(4, Material.SAND).addIngredient(1, Material.COAL), true);
        }
        service.roads(com.sack.rpgroll.vehicles.drive.Roads.read(getConfig().getConfigurationSection("roads"), getLogger()::warning), getConfig().getInt("roads.marks-per-chunk", 80));
        Menus menus = new Menus(this, service, items, catalog, texts, access, f -> api.fluidName(f, texts.locale), staff(texts));
        var events = getServer().getPluginManager();
        events.registerEvents(service.digger(), this);
        events.registerEvents(new VehicleListener(this, service, items, catalog, menus, texts, getConfig().getInt("limits.per-player", 2),
                getConfig().getInt("limits.per-chunk", 4), Set.copyOf(getConfig().getStringList("disabled-worlds"))), this);
        events.registerEvents(new RoadListener(this, service, roller, texts), this);
        getServer().getScheduler().runTaskTimer(this, service::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, menus::refresh, 10, 10);
        VehiclesCommand command = new VehiclesCommand(api, service, items, catalog, texts, getConfig().getBoolean("debug"), () -> {
            catalog.become(files());
            register(catalog, items);
            service.reload(catalog);
        });
        BrigadierCommands.register(this, "rpgvehicles", texts.raw("command.description"), List.of("vehicles"), command, command, "rpgvehicles.use");
        for (World w : getServer().getWorlds()) for (Chunk c : w.getLoadedChunks()) if (service.unsettled(c)) service.settle(c);
        getLogger().info(catalog.vehicles().size() + " vehículos y " + catalog.modules().size() + " módulos; " + service.all().size() + " guardados.");
    }

    @Override
    public void onDisable() {
        if (service == null) return;
        service.removeBodies();
        api.storage().flush(); // va detrás de lo que ya esté en la cola de la base, que Utilities vacía al apagarse
        api.storage().companion(this, null);
    }

    /** Con RPGRoll-Workers, sus maquinistas atienden las plantas y sus perforistas llevan las perforadoras; null sin él, o si algo suyo no encaja. */
    private ChestPick staff(Texts texts) {
        Plugin workers = getServer().getPluginManager().getPlugin("RPGRoll-Workers");
        if (workers == null || !workers.isEnabled()) return null;
        Attendant plants = service.attendant(getConfig().getDouble("workers.reach", 24), getConfig().getInt("workers.load", 64));
        try {
            boolean fresh = false;
            List<String> ids = new ArrayList<>(List.of(Machinist.ID));
            for (Autopilot.Job job : Autopilot.Job.values()) ids.add(job.id);
            for (String id : ids) {
                File job = new File(workers.getDataFolder(), "professions/" + id + ".yml");
                if (job.exists()) continue;
                fresh = true;
                try (java.io.InputStream in = getResource("professions/" + id + ".yml")) {
                    java.nio.file.Files.createDirectories(job.toPath().getParent());
                    java.nio.file.Files.copy(in, job.toPath());
                }
            }
            Machinist.register(plants);
            Operator.register(service.autopilot(), plants.reach());
            if (fresh) Machinist.reread();
        } catch (java.io.IOException | RuntimeException | LinkageError e) { // sin maquinistas, las máquinas siguen valiendo
            getLogger().log(java.util.logging.Level.WARNING, "RPGRoll-Workers está, pero no se pudieron dar de alta sus oficios", e);
            return null;
        }
        ChestPick pick = new ChestPick(plants, texts, Math.max(8, getConfig().getInt("workers.mine.length", 48)), Math.max(1, getConfig().getInt("workers.mine.lanes", 9)));
        getServer().getPluginManager().registerEvents(pick, this);
        return pick;
    }

    /** Saca del jar los archivos de vehicles/ y modules/ que falten; lo que ya esté en la carpeta no se toca. */
    private void copyFiles() {
        try (java.util.jar.JarFile jar = new java.util.jar.JarFile(getFile())) {
            jar.stream().map(java.util.zip.ZipEntry::getName).filter(n -> n.endsWith(".yml") && (n.startsWith("vehicles/") || n.startsWith("modules/")))
                    .filter(n -> !new File(getDataFolder(), n).exists()).toList().forEach(n -> saveResource(n, false));
        } catch (java.io.IOException e) {
            getLogger().log(java.util.logging.Level.SEVERE, "No se pudieron copiar los archivos del jar", e);
        }
    }

    private Catalog files() {
        return Catalog.load(getDataFolder().toPath().resolve("vehicles"), getDataFolder().toPath().resolve("modules"));
    }

    private final Set<String> registered = new java.util.HashSet<>();

    /** Da de alta en Utilities los que aún no lo estén. Se busca por su id cada vez: así una recarga cambia también el ítem. */
    private void register(Catalog catalog, VehicleItems items) {
        java.util.stream.Stream.concat(catalog.vehicles().keySet().stream(), catalog.modules().keySet().stream()).filter(registered::add).forEach(id -> {
            try {
                api.registerItem(this, id, () -> made(catalog, items, id));
            } catch (IllegalArgumentException e) { // un archivo de más no puede dejar sin vehículos al servidor
                getLogger().warning(id + ".yml no se podrá fabricar ni dar: " + e.getMessage());
            }
        });
    }

    private static org.bukkit.inventory.ItemStack made(Catalog catalog, VehicleItems items, String id) {
        if (catalog.vehicles().containsKey(id)) return items.fresh(catalog.vehicles().get(id));
        return catalog.modules().containsKey(id) ? items.module(catalog.modules().get(id)) : org.bukkit.inventory.ItemStack.empty();
    }

    private Set<Material> deny() {
        Set<Material> out = EnumSet.noneOf(Material.class);
        for (String s : getConfig().getStringList("digging.deny")) {
            Material m = Material.matchMaterial(s);
            if (m == null) getLogger().warning("digging.deny: material desconocido: " + s);
            else out.add(m);
        }
        return out;
    }

    private static void hud(UtilitiesApi api, Texts lang, Player p, Vehicle v) {
        p.sendActionBar(lang.component("drive.hud", "energy", v.energy * 100 / v.battery(), "used", v.cargoUsed(), "size", v.cargo().size(),
                "speed", String.format(java.util.Locale.ROOT, "%.1f", Math.abs(v.speed)), "y", (int) Math.floor(v.y), "status", (v.tank() == 0 ? "" : lang.raw("tank.hud", "fluid", v.fluid == null ? lang.raw("tank.empty") : api.fluidName(v.fluid, lang.locale), "stored", PanelMenu.buckets(v.mB),
                        "capacity", PanelMenu.buckets(v.tank())) + " " + (v.made == null ? "" : lang.raw("tank.hud", "fluid", api.fluidName(v.made, lang.locale), "stored", PanelMenu.buckets(v.madeMb), "capacity", PanelMenu.buckets(v.tank())) + " ")) + lang.raw("status." + v.status) + (v.heat < 50 ? "" : lang.raw("drive.heat", "heat", Math.round(v.heat)))));
    }

    /** 1.2 o más: la que deja guardar a las expansiones junto con los dispositivos. */
    static boolean enough(String version) {
        String[] n = version.split("[.-]");
        try {
            int major = Integer.parseInt(n[0]);
            return major > 1 || major == 1 && n.length > 1 && Integer.parseInt(n[1]) >= 2;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
