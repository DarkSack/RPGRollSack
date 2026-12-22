package com.sack.rpgroll.cooking;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.common.recipe.RecipeSource;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.cooking.command.CookingCommand;
import com.sack.rpgroll.cooking.gui.BookListener;
import com.sack.rpgroll.cooking.gui.CookingMenu;
import com.sack.rpgroll.cooking.gui.CookingMenus;
import com.sack.rpgroll.cooking.gui.CookingServices;
import com.sack.rpgroll.cooking.gui.RecipeMenu;
import com.sack.rpgroll.cooking.gui.StationMenu;
import com.sack.rpgroll.cooking.integration.CookingRecipeSource;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.CraftRecipes;
import com.sack.rpgroll.cooking.item.ExternalItems;
import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.item.VanillaGuard;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Problem;
import com.sack.rpgroll.cooking.station.HeatSource;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.KitchenHolder;
import com.sack.rpgroll.cooking.station.StationCodec;
import com.sack.rpgroll.cooking.station.StationDisplays;
import com.sack.rpgroll.cooking.station.StationListener;
import com.sack.rpgroll.cooking.station.StationRepository;
import com.sack.rpgroll.cooking.station.StationService;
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
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.stream.Collectors;

/** RPGRoll-Cooking: cocina por pasos. Aquí solo se arranca, se recarga y se cierra. */
public final class CookingPlugin extends JavaPlugin implements Listener {

    private static final List<String> CONTENT = List.of("ingredients", "foods", "utensils", "stations", "recipes");

    private final KitchenHolder kitchen = new KitchenHolder();
    private final CraftRecipes crafts = new CraftRecipes(new ServerRecipes(() -> kitchen.get().items()));
    private LangManager lang;
    private String language = "es";
    private boolean packServed;
    private StationService stations;
    private boolean started;

    @Override
    public void onEnable() {
        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN) || !LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ResourceCopier copier = new ResourceCopier(this);
        copier.copyFiles(List.of(new ResourceFile("config.yml", "config.yml", true)));
        copier.copyDirectories(CONTENT);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        packServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (packServed) {
            getLogger().info("✔ Ítems, estaciones y menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        load();

        StationRepository repository = new StationRepository(new StationCodec<>(
                items -> ItemStack.serializeItemsAsBytes(items.stream().map(i -> i == null ? ItemStack.empty() : i).toList()),
                bytes -> Arrays.stream(ItemStack.deserializeItemsFromBytes(bytes)).map(i -> i.isEmpty() ? null : i)
                        .collect(Collectors.toList())));
        stations = new StationService(kitchen, repository, new StationDisplays(this::look, this::partLook), Protection::canBreak);
        CookingServices services = new CookingServices(stations, lang, () -> language, this::reload);

        Things.give(this, ItemRef.OWN, () -> kitchen.get().content().items().stream().map(CookItem::id).toList(),
                id -> kitchen.get().items().create(ItemRef.own(id), 1));
        RecipeSource.register(this, new CookingRecipeSource(services));
        CookingCommand command = new CookingCommand(services, getServer()::getPlayerExact,
                () -> getServer().getOnlinePlayers().stream().map(Player::getName).toList());
        BrigadierCommands.register(this, "rpgcooking", "Cocina de RPGRoll", List.of(), command, command, "rpgcooking.use");

        Predicate<Block> opens = block -> block.getType().isInteractable()
                && !(block.getBlockData() instanceof Campfire); // la olla se pone encima sin agacharse
        getServer().getPluginManager().registerEvents(new VanillaGuard(), this);
        getServer().getPluginManager().registerEvents(new BookListener(services, opens), this);
        getServer().getPluginManager().registerEvents(this, this);

        // Un tick después ya están los ítems de los demás módulos: una estación que cargara antes devolvería los pedidos
        // de una receta que los usa, porque para ella aún no existiría.
        getServer().getScheduler().runTask(this, () -> {
            load().forEach(p -> getLogger().warning("• " + p.where() + ": " + lang.raw("problem." + p.key(), numbered(p))
                    .replaceAll("&[0-9a-f]", "")));
            getServer().getPluginManager().registerEvents(new StationListener(stations, lang,
                    (player, station) -> new StationMenu(player, services, station).open(),
                    (player, block, item) -> Protection.canPlace(player, List.of(block), item), opens), this);
            started = true;
            for (World world : getServer().getWorlds()) {
                for (Chunk chunk : world.getLoadedChunks()) {
                    stations.load(chunk);
                    if (chunk.isEntitiesLoaded()) {
                        stations.entitiesLoaded(chunk, List.of(chunk.getEntities()));
                    }
                }
            }
            getServer().getScheduler().runTaskTimer(this, stations::tick, StationService.PERIOD, StationService.PERIOD);
            getServer().getScheduler().runTaskTimer(this, this::turnRecipes, 20, 20);
            getLogger().info("✔ RPGRoll-Cooking: " + kitchen.get().content().items().size() + " ítems y "
                    + kitchen.get().content().recipes().size() + " recetas.");
        });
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
        CookingMenus.register(config.getString("menus.pack", "auto"), packServed);
        List<Problem> problems = kitchen.load(ContentRegistry.load(folder, ExternalItems::exists), this::build);
        registerCrafts();
        return problems;
    }

    private Kitchen build(ContentRegistry content) {
        Effort effort = new Effort(content);
        CookingItems items = new CookingItems(content, effort, language, packServed, ExternalItems::create);
        Set<ItemRef> foreign = content.recipes().stream().flatMap(r -> CookPlan.costs(r).stream())
                .flatMap(p -> p.options().stream()).filter(ref -> !ref.isOwn() && !ref.type().equals(ItemRef.VANILLA))
                .collect(Collectors.toSet());
        Path folder = getDataFolder().toPath().resolve("stations");
        return new Kitchen(content, effort, new ItemMatcher(foreign, ExternalItems::create), items::create,
                HeatSource.load(YamlConfiguration.loadConfiguration(folder.resolve("_heat.yml").toFile()))::at,
                HeatSource.fuel(YamlConfiguration.loadConfiguration(folder.resolve("_fuel.yml").toFile()), CookingPlugin::tag));
    }

    private static Collection<Material> tag(String name) {
        NamespacedKey key = NamespacedKey.fromString(name);
        Tag<Material> tag = key == null ? null : Bukkit.getTag(Tag.REGISTRY_ITEMS, key, Material.class);
        return tag == null ? List.of() : tag.getValues();
    }

    /** Quien tenga un menú abierto vería recetas que ya no son: se cierran, menos el que pidió la recarga desde el suyo. */
    private List<Problem> reload() {
        List<Problem> problems = load();
        closeMenus(StationMenu.class);
        return problems;
    }

    private void registerCrafts() {
        crafts.register(CraftRecipes.read(getDataFolder().toPath()).stream()
                .filter(shape -> kitchen.get().content().item(shape.item()).isPresent()
                        && shape.keys().values().stream().allMatch(ref -> kitchen.get().items().create(ref, 1).isPresent()))
                .toList());
        Bukkit.updateRecipes();
        getServer().getOnlinePlayers().forEach(p -> p.discoverRecipes(crafts.keys()));
    }

    /** {@code /minecraft:reload} borra las recetas de los plugins. */
    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent e) {
        registerCrafts();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        e.getPlayer().discoverRecipes(crafts.keys());
    }

    /** El modelo de una estación; sin el paquete, el bloque vanilla que se le parece. */
    private ItemStack look(String station, boolean lit) {
        ItemStack item = kitchen.get().items().create(ItemRef.own(station), 1).orElseGet(() -> ItemStack.of(Material.BARREL));
        return packServed ? modelled(item, station + (lit ? "_on" : "")) : item;
    }

    /** La pieza que se mueve; sin el paquete no hay ninguna que se le parezca. */
    private ItemStack partLook(String station) {
        return packServed ? modelled(ItemStack.of(Material.BARREL), station + "_part") : null;
    }

    private static ItemStack modelled(ItemStack item, String model) {
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(CookingItems.NAMESPACE, "station/" + model));
        item.setItemMeta(meta);
        return item;
    }

    private void turnRecipes() {
        for (Player player : getServer().getOnlinePlayers()) {
            if (GUIListener.getActiveGUI(player) instanceof RecipeMenu menu) {
                menu.tick();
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
        step(stations::close);
        step(crafts::unregister);
    }

    private void step(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Al apagar", e);
        }
    }
}
