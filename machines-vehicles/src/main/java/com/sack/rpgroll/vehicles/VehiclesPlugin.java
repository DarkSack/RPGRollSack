package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.gui.Menus;
import com.sack.rpgroll.vehicles.gui.VehicleMenu;
import com.sack.rpgroll.vehicles.store.VehicleMigrations;
import com.sack.rpgroll.vehicles.store.VehicleStore;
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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/** RPGRoll-Vehicles: vehículos que se conducen y pican, sobre la energía, las máquinas y la base de datos de RPGRoll-Utilities. */
public final class VehiclesPlugin extends JavaPlugin {
    private static final String BASE = "RPGRoll-Utilities";
    private static final List<String> VEHICLES = List.of("light_drill");
    private static final List<String> MODULES = List.of("drill_light", "drill_industrial", "wheels_light", "tracks_light", "crate_small", "crate_large");

    private static final class Texts extends LangManager implements ExpansionTexts {
        private Texts(Plugin plugin) {
            super(plugin, List.of("es", "en", "pt_BR"), "es");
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
            getLogger().severe(getName() + " necesita " + BASE + " 1.1.0 o posterior activo; se desactiva.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        VEHICLES.forEach(id -> copy("vehicles/" + id + ".yml"));
        MODULES.forEach(id -> copy("modules/" + id + ".yml"));
        Catalog catalog = Catalog.load(getDataFolder().toPath().resolve("vehicles"), getDataFolder().toPath().resolve("modules"));
        catalog.problems().forEach(p -> getLogger().warning("Se omite " + p));

        boolean pack = ModuleAssetSync.registerEmbeddedPack(this);
        if (pack) getLogger().info("✔ Modelos registrados en SackResourcePack (aplica con /srp publish).");
        MenuSkin.register(VehicleMenu.MODULE, MenuSkin.of(getConfig().getString("menus.pack", ""), "rpgroll_vehicles:menus", pack));

        Texts texts = new Texts(this);
        api.registerTexts(this, texts);
        VehicleItems items = new VehicleItems(texts, catalog);
        try {
            catalog.vehicles().values().forEach(v -> api.registerItem(this, v.id(), () -> items.fresh(v)));
            catalog.modules().values().forEach(m -> api.registerItem(this, m.id(), () -> items.module(m)));
            // Las tablas y los vehículos se leen antes de seguir: sin ellos no se sabe qué ítem es una copia.
            service = api.registerMigrations(new VehicleMigrations())
                    .thenCompose(ok -> VehicleStore.load(api.storage(), System::currentTimeMillis))
                    .thenApply(l -> new VehicleService(api, catalog, l, deny(), getConfig().getInt("digging.per-vehicle", 2),
                            getConfig().getInt("digging.per-server", 8), (p, v) -> hud(texts, p, v), getLogger())).join();
        } catch (RuntimeException e) {
            getLogger().log(java.util.logging.Level.SEVERE, "No se pudieron cargar los vehículos; " + getName() + " se desactiva.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        api.registerDevice(this, new DockType(api, () -> service, getConfig().getLong("dock.capacity", 20_000), getConfig().getLong("dock.transfer", 200)));
        api.registerRecipes(this, new File(getDataFolder(), "recipes.yml"));
        api.storage().companion(this, service.store());

        BiPredicate<Player, Vehicle> access = (p, v) -> v.owner.equals(p.getUniqueId()) || api.trusts(v.owner, p.getUniqueId()) || p.hasPermission("rpgvehicles.admin");
        Menus menus = new Menus(this, service, items, catalog, texts, access);
        var events = getServer().getPluginManager();
        events.registerEvents(new GUIListener(this), this);
        events.registerEvents(service.digger(), this);
        events.registerEvents(new VehicleListener(this, service, items, catalog, menus, texts, getConfig().getInt("limits.per-player", 2),
                getConfig().getInt("limits.per-chunk", 4), Set.copyOf(getConfig().getStringList("disabled-worlds"))), this);
        getServer().getScheduler().runTaskTimer(this, service::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, menus::refresh, 10, 10);
        VehiclesCommand command = new VehiclesCommand(api, service, items, catalog, texts, getConfig().getBoolean("debug"));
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

    private void copy(String file) {
        if (!new File(getDataFolder(), file).exists()) saveResource(file, false);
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

    private static void hud(LangManager lang, Player p, Vehicle v) {
        p.sendActionBar(lang.component("drive.hud", "energy", v.energy * 100 / v.def.battery(), "used", v.cargoUsed(), "size", v.cargo().size(),
                "speed", String.format(java.util.Locale.ROOT, "%.1f", Math.abs(v.speed)), "y", (int) Math.floor(v.y), "status", lang.raw("status." + v.status)));
    }

    /** 1.1 o más: la que deja guardar a las expansiones junto con los dispositivos. */
    static boolean enough(String version) {
        String[] n = version.split("[.-]");
        try {
            int major = Integer.parseInt(n[0]);
            return major > 1 || major == 1 && n.length > 1 && Integer.parseInt(n[1]) >= 1;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
