package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.chef.ChefCooks;
import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.chef.ChefService;
import com.sack.rpgroll.cooking.chef.ChefStore;
import com.sack.rpgroll.cooking.chef.Unlocks;
import com.sack.rpgroll.cooking.crop.Garden;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.World;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Jugadores mirando los menús sin servidor: qué hay en cada casilla y qué pasa al pulsarla. */
public final class Screen {

    public final World world = new World();
    /** Cada mensaje es su clave con sus datos: «station.time [seconds, 30]». */
    public final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() != Component.class ? null
            : Component.text(i.getArgument(0) + (i.getRawArguments()[1] instanceof Object[] o && o.length > 0
            ? " " + Arrays.toString(Arrays.stream(o).map(Screen::plain).toArray()) : "")));
    public final PlayerInventory bag;
    public final Player player;
    public int reloads;
    public boolean serves = true;
    /** Lo que dirá la próxima recarga. */
    public List<com.sack.rpgroll.cooking.registry.Problem> problems = List.of();
    /** El del jugador. Empieza sabiéndolo todo, que es de lo que va casi todo lo demás. */
    public final Chef chef = new Chef();
    public final org.bukkit.configuration.file.YamlConfiguration progression = new org.bukkit.configuration.file.YamlConfiguration();
    public final java.util.Set<String> tried = new java.util.HashSet<>();
    public final ChefService chefs;
    public final ChefCooks cooks;
    /** La bolsa, por ítem: aquí no hay bytes que valgan. */
    public final com.sack.rpgroll.cooking.item.Bags bags = new com.sack.rpgroll.cooking.item.Bags(world::write, world::read);
    public final CookingServices services;
    public final Garden garden;
    public final com.sack.rpgroll.cooking.restaurant.Purse purse = new com.sack.rpgroll.cooking.restaurant.Purse();
    public final com.sack.rpgroll.cooking.restaurant.RestaurantService restaurants;
    public final com.sack.rpgroll.cooking.contest.ContestService contests;
    public long now = 1_000_000;
    /** Las tandas acabadas de las que se avisó. */
    public final List<String> told = new java.util.ArrayList<>();
    public final com.sack.rpgroll.cooking.crop.Greenhouses greenhouses = new com.sack.rpgroll.cooking.crop.Greenhouses(List::of, block ->
            block.getType() == org.bukkit.Material.GLASS ? com.sack.rpgroll.cooking.crop.Greenhouse.Cell.GLASS
                    : block.getType() == org.bukkit.Material.STONE ? com.sack.rpgroll.cooking.crop.Greenhouse.Cell.WALL
                    : com.sack.rpgroll.cooking.crop.Greenhouse.Cell.EMPTY, () -> 0);
    public final com.sack.rpgroll.cooking.nutrition.NutritionService nutrition;
    {
        progression.set("locks", false);
    }

    private final Map<org.bukkit.NamespacedKey, byte[]> saved = new HashMap<>();
    private final Map<Inventory, Map<Integer, String>> shown = new HashMap<>();
    private final Map<UUID, Player> online = new HashMap<>();
    private long players = 10;

    public Screen(ItemStack... carried) {
        world.content = Bundled.get();
        chefs = new ChefService(new ChefStore() {
            @Override
            public java.util.concurrent.CompletableFuture<Chef> load(UUID id) {
                return java.util.concurrent.CompletableFuture.completedFuture(chef);
            }

            @Override
            public java.util.concurrent.CompletableFuture<Void> save(UUID id, Chef saved) {
                return java.util.concurrent.CompletableFuture.completedFuture(null);
            }
        }, () -> new Unlocks(world.content, ChefRules.read(progression)), Runnable::run, mock(ChefService.Listener.class));
        cooks = new ChefCooks(() -> world.service.kitchen(), chefs, (p, dish) -> tried.contains(dish), new java.util.Random(4),
                (by, recipe, made, edible) -> told.add(recipe.id() + " " + made.getAmount() + " " + edible));
        world.chefs = cooks;
        world.restart();
        garden = new Garden(world);
        restaurants = new com.sack.rpgroll.cooking.restaurant.RestaurantService(new com.sack.rpgroll.cooking.restaurant.Books(), world.service, purse,
                () -> com.sack.rpgroll.cooking.restaurant.RestaurantRules.read(progression), () -> now, Runnable::run,
                mock(com.sack.rpgroll.cooking.restaurant.RestaurantService.Listener.class));
        contests = new com.sack.rpgroll.cooking.contest.ContestService(new com.sack.rpgroll.cooking.contest.Board(), () -> world.service.kitchen(), Map::of,
                () -> now, Runnable::run, mock(com.sack.rpgroll.cooking.contest.ContestService.Events.class));
        services = new CookingServices(world.service, garden.service, cooks, look -> Live.stack(com.sack.rpgroll.cooking.model.ItemRef.own(look), 1), this::nutrition,
                () -> serves, lang, () -> "es", () -> {
            reloads++;
            return problems;
        }, bags, world.chains, restaurants, contests, greenhouses);
        ItemStack[] slots = Arrays.copyOf(carried, 36);
        bag = Live.inventory(slots);
        player = player(bag);
        CookingMenus.register("", false);
        org.bukkit.persistence.PersistentDataContainer pdc = mock(org.bukkit.persistence.PersistentDataContainer.class);
        when(player.getPersistentDataContainer()).thenReturn(pdc);
        when(pdc.get(any(), any(org.bukkit.persistence.PersistentDataType.class))).thenAnswer(i -> saved.get(i.<org.bukkit.NamespacedKey>getArgument(0)));
        doAnswer(i -> saved.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(org.bukkit.persistence.PersistentDataType.class), any());
        doAnswer(i -> saved.remove(i.<org.bukkit.NamespacedKey>getArgument(0))).when(pdc).remove(any());
        nutrition = new com.sack.rpgroll.cooking.nutrition.NutritionService(world.service::kitchen,
                mock(com.sack.rpgroll.cooking.nutrition.NutritionService.Body.class), null, null, lang, () -> "es");
        nutrition.join(player);
        chefs.join(player.getUniqueId());
    }

    private com.sack.rpgroll.cooking.nutrition.NutritionService nutrition() {
        return nutrition;
    }

    /** Como si sus datos fueran de una versión más nueva. */
    void lockNutrition() {
        nutrition.quit(player);
        saved.replaceAll((k, v) -> new byte[]{9});
        nutrition.join(player);
    }

    public Player player(PlayerInventory inventory) {
        Player p = world.player(inventory);
        UUID id = new UUID(5, players++);
        when(p.getUniqueId()).thenReturn(id);
        when(p.getName()).thenReturn("J" + id.getLeastSignificantBits());
        online.put(id, p);
        doAnswer(i -> {
            GUIListener.unregisterGUI(p);
            return null;
        }).when(p).closeInventory();
        GUIListener.unregisterGUI(p);
        return p;
    }

    static Object plain(Object value) {
        return value instanceof Component c ? PlainTextComponentSerializer.plainText().serialize(c) : value;
    }

    public void withServer(Runnable action) {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<MenuIcons> icons = mockStatic(MenuIcons.class, Mockito.CALLS_REAL_METHODS)) {
            bukkit.when(() -> Bukkit.createInventory(ArgumentMatchers.<InventoryHolder>any(), anyInt(), any(Component.class)))
                    .thenAnswer(i -> inventory());
            icons.when(() -> MenuIcons.icon(any(), any(), any())).thenAnswer(i -> item(i.getArgument(0) + "", i.getArgument(1),
                    i.getArgument(2)));
            icons.when(() -> MenuIcons.named(any(), any(), any())).thenAnswer(i -> item(i.getArgument(0) + "", i.getArgument(1),
                    i.getArgument(2)));
            icons.when(() -> MenuIcons.withLore(any(), any())).thenAnswer(i -> item(i.getArgument(0) + "", null, i.getArgument(1)));
            icons.when(() -> MenuIcons.glow(any())).thenAnswer(i -> item(i.getArgument(0) + " (brilla)", null, List.of()));
            bukkit.when(() -> Bukkit.getWorld(any(UUID.class))).thenReturn(world.world);
            bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(i -> online.get(i.<UUID>getArgument(0)));
            action.run();
        }
    }

    private static ItemStack item(String base, Component name, List<Component> lore) {
        ItemStack item = mock(ItemStack.class);
        String text = base + (name == null ? "" : " " + plain(name)) + (lore.isEmpty() ? "" : " " + lore.stream().map(Screen::plain).toList());
        when(item.toString()).thenReturn(text);
        return item;
    }

    private Inventory inventory() {
        Map<Integer, String> slots = new HashMap<>();
        Inventory inventory = mock(Inventory.class, i -> {
            if (i.getMethod().getName().equals("clear")) {
                slots.clear();
            } else if (i.getMethod().getName().equals("setItem")) {
                slots.remove(i.<Integer>getArgument(0));
                if (i.getArgument(1) != null) {
                    slots.put(i.getArgument(0), i.getArgument(1).toString());
                }
            }
            return Mockito.RETURNS_DEFAULTS.answer(i);
        });
        shown.put(inventory, slots);
        return inventory;
    }

    public void open(Supplier<InventoryGUI> menu) {
        withServer(() -> menu.get().open());
    }

    public Station openStation(StationKind kind) {
        Station station = world.place(kind);
        open(() -> new StationMenu(player, services, station));
        return station;
    }

    public InventoryGUI current() {
        return GUIListener.getActiveGUI(player);
    }

    public void click(int slot) {
        click(slot, ClickType.LEFT);
    }

    public void click(int slot, ClickType type) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getClick()).thenReturn(type);
        when(event.getRawSlot()).thenReturn(slot);
        withServer(() -> current().handleClick(event));
        Mockito.verify(event).setCancelled(true);
    }

    /** Clic en la mochila con el menú abierto. */
    public void clickBag(int slot, ClickType type) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getClick()).thenReturn(type);
        when(event.getSlot()).thenReturn(slot);
        withServer(() -> current().handlePlayerInventoryClick(event));
    }

    public String at(int slot) {
        return at(player, slot);
    }

    /** Lo que ve ese jugador en una casilla; vacío si no hay nada. */
    public String at(Player who, int slot) {
        InventoryGUI gui = GUIListener.getActiveGUI(who);
        return gui == null ? "" : shown.get(gui.getInventory()).getOrDefault(slot, "");
    }

    /** Las casillas ocupadas de ese tramo, en orden. */
    public List<String> between(int from, int to) {
        List<String> out = new ArrayList<>();
        for (int i = from; i <= to; i++) {
            if (!at(i).isEmpty()) {
                out.add(at(i));
            }
        }
        return out;
    }

    public int slotOf(String text) {
        for (int i = 0; i < 54; i++) {
            if (at(i).contains(text)) {
                return i;
            }
        }
        throw new AssertionError(text + " no está: " + between(0, 53));
    }
}
