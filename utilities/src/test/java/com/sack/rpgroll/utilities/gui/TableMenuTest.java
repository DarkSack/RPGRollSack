package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * El menú de una mesa con inventarios falsos: {@code top} es lo que se ve en el menú y {@code storage}, las 36
 * casillas del jugador. Un texto del idioma es aquí su clave seguida de sus valores.
 */
class TableMenuTest {
    private static final int PREV = 45;
    private static final int SEARCH = 48;
    private static final int ENERGY = 49;
    private static final int ACCESS = 52;
    private static final int NEXT = 53;
    private static final UtilRecipe WIRE = recipe("wire", 2, 1000, new Part("wire", 2), new Part("COPPER_INGOT", 1));

    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(
            id -> id.startsWith("gone") ? Optional.empty() : Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> false, m -> stacks.of(m.name(), 1), stacks);
    private final Map<Inventory, ItemStack[]> contents = new HashMap<>();
    private final Map<ItemStack, Material> buttons = new HashMap<>();
    private final Map<ItemStack, String> texts = new HashMap<>();
    private final GUIListener listener = new GUIListener(mock(Plugin.class));
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory playerInventory = mock(PlayerInventory.class);
    private final ChunkIndex index = new ChunkIndex();
    private final TrustRepository trust = mock(TrustRepository.class);
    private final ChatPromptManager prompts = mock(ChatPromptManager.class);
    private final LangManager lang = mock(LangManager.class, inv -> switch (inv.getMethod().getName()) {
        case "raw" -> text(inv.getArguments());
        case "component" -> Component.text(text(inv.getArguments()));
        default -> null;
    });
    /** El último menú abierto y su contenido; siguen aquí al cerrarlo. {@code viewing} es lo que se ve ahora. */
    private Inventory topInventory;
    private ItemStack[] top;
    private Inventory viewing;
    private Location location = new Location(null, 1.5, 2.5, 3.5); // el centro del bloque de device()
    private ItemStack[] storage = new ItemStack[36];
    private RecipeRegistry recipes = new RecipeRegistry(List.of(WIRE));
    private boolean allowed = true;
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ItemBuilder> fillers;
    private MockedConstruction<ItemBuilder> builders;

    private static String text(Object[] args) {
        return Arrays.stream(args).map(a -> a instanceof ComponentLike c ? plain(c.asComponent()) : String.valueOf(a))
                .collect(Collectors.joining(" "));
    }

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    private static UtilRecipe recipe(String id, int tier, long energy, Part output, Part... inputs) {
        return new UtilRecipe(id, TableType.id(tier), tier, 0, List.of(inputs), output, energy);
    }

    @BeforeEach void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), nullable(Component.class)))
                .thenAnswer(i -> inventory(i.getArgument(1)));
        fillers = mockStatic(ItemBuilder.class);
        builders = mockConstruction(ItemBuilder.class, withSettings().defaultAnswer(RETURNS_SELF), (b, ctx) -> {
            ItemStack built = mock(ItemStack.class);
            buttons.put(built, (Material) ctx.arguments().get(0));
            when(b.setName(any())).thenAnswer(i -> {
                texts.put(built, plain(i.getArgument(0)));
                return b;
            });
            when(b.build()).thenReturn(built);
        });
        when(player.openInventory(any(Inventory.class))).thenAnswer(i -> {
            closeView();
            viewing = topInventory = i.getArgument(0);
            top = contents.get(topInventory);
            return null;
        });
        doAnswer(i -> {
            closeView();
            return null;
        }).when(player).closeInventory();
        when(world.getName()).thenReturn("w");
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(i -> location);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isConnected()).thenReturn(true);
        when(player.getInventory()).thenReturn(playerInventory);
        when(playerInventory.getStorageContents()).thenAnswer(i -> storage.clone());
        doAnswer(i -> {
            storage = i.getArgument(0);
            return null;
        }).when(playerInventory).setStorageContents(any());
        when(trust.trusted(any())).thenReturn(new CompletableFuture<>());
        stacks.setup = (k, s) -> when(s.translationKey()).thenReturn("vanilla." + k);
    }

    private Inventory inventory(int size) {
        Inventory inv = mock(Inventory.class);
        ItemStack[] slots = new ItemStack[size];
        contents.put(inv, slots);
        when(inv.getSize()).thenReturn(size);
        doAnswer(i -> {
            slots[i.<Integer>getArgument(0)] = i.getArgument(1);
            return null;
        }).when(inv).setItem(anyInt(), any());
        doAnswer(i -> {
            Arrays.fill(slots, null);
            return null;
        }).when(inv).clear();
        return inv;
    }

    /** Como el servidor: cerrar lo que se ve, o abrir otra cosa encima (también lo mismo), lanza su cierre. */
    private void closeView() {
        if (viewing == null) return;
        InventoryCloseEvent e = mock(InventoryCloseEvent.class);
        when(e.getPlayer()).thenReturn(player);
        when(e.getInventory()).thenReturn(viewing);
        viewing = null;
        listener.onInventoryClose(e);
    }

    @AfterEach void tearDown() {
        GUIListener.unregisterGUI(player);
        builders.close();
        fillers.close();
        bukkit.close();
    }

    private Device device(int tier, long stored) {
        Device d = new Device(UUID.randomUUID(), TestBlocks.table(tier), new BlockPos("w", 1, 2, 3),
                UUID.randomUUID(), "PUBLIC", DeviceState.OFF, new HashMap<>(), mock(DeviceInventory.class));
        if (stored > 0) d.data.put("energy", Long.toString(stored));
        index.put(d);
        return d;
    }

    private static Device reloaded(Device d) {
        return new Device(d.id, d.type, d.pos, d.owner, d.access, d.state, new HashMap<>(d.data), d.inventory);
    }

    private java.util.function.Function<ItemStack, String> names = s -> "";

    private TableMenu open(Device d, String query) {
        TableMenu menu = new TableMenu(player, d, lang, index, trust, Runnable::run, (p, dev) -> allowed,
                () -> recipes, items, stacks, prompts, names, query);
        menu.open();
        return menu;
    }

    private void click(TableMenu menu, int slot, ClickType type) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(type);
        when(e.getRawSlot()).thenReturn(slot);
        menu.handleClick(e);
        verify(e).setCancelled(true);
    }

    private List<String> dump() {
        return Arrays.stream(storage).filter(s -> !stacks.empty(s)).map(s -> stacks.kind(s) + " x" + s.getAmount())
                .toList();
    }

    /** Las recetas que se ven, por su icono. */
    private List<String> shown() {
        return Arrays.stream(top, 0, 45).map(stacks::kind).filter(k -> k != null).map(k -> k.substring(6)).toList();
    }

    private static List<String> ids(int from, int to) {
        return IntStream.range(from, to).mapToObj(i -> "r" + i).toList();
    }

    private void assertNothingCrafted(Device d, Map<String, String> data, List<String> before) {
        verify(playerInventory, never()).setStorageContents(any());
        assertEquals(before, dump());
        assertEquals(data, d.data);
        assertFalse(d.dirty);
    }

    @Test void clickCraftsOneAndShiftUpToSixtyFour() {
        Device d = device(2, 100_000);
        storage[0] = stacks.of("COPPER_INGOT", 64);
        storage[9] = stacks.of("COPPER_INGOT", 10);
        TableMenu menu = open(d, "");
        assertDrawn("have", 74, "100,000");

        click(menu, 0, ClickType.LEFT);
        assertDrawn("have", 73, "99,000");
        assertEquals(List.of("COPPER_INGOT x63", "PAPER#wire x2", "COPPER_INGOT x10"), dump());
        assertEquals(99_000, EnergySpec.stored(d));
        assertTrue(d.dirty, "así se guarda en el volcado y al cerrar el menú");
        verify(playerInventory, times(1)).setStorageContents(any());

        // 64 vueltas: 63 lingotes de la primera pila y 1 de la otra; 2 + 128 cables
        click(menu, 0, ClickType.SHIFT_LEFT);
        assertDrawn("have", 9, "35,000");
        assertEquals(35_000, EnergySpec.stored(d));
        verify(playerInventory, times(2)).setStorageContents(any());
        assertEquals(Map.of("COPPER_INGOT", 9, "PAPER#wire", 130), Arrays.stream(storage)
                .filter(s -> !stacks.empty(s))
                .collect(Collectors.toMap(stacks::kind, ItemStack::getAmount, Integer::sum)));
        verify(lang, never()).send(any(), any());
    }

    /** Lo que enseñan ahora el icono de {@link #WIRE} y la energía. */
    private void assertDrawn(String line, int have, String stored) {
        assertEquals(List.of("menu.table." + line + " item vanilla.COPPER_INGOT have " + have + " need 1",
                "menu.table.cost energy 1,000", "menu.table.hint"), lore(top[0]));
        assertEquals("menu.device.energy stored " + stored + " capacity 100,000", texts.get(top[ENERGY]));
    }

    @Test void failedCraftRedrawsWhatChangedSinceItWasDrawn() {
        Device d = device(2, 5000);
        storage[0] = stacks.of("COPPER_INGOT", 5);
        TableMenu menu = open(d, "");
        assertDrawn("have", 5, "5,000");
        storage[0] = null;
        d.data.put("energy", "4000");

        click(menu, 0, ClickType.LEFT);

        verify(lang).send(player, "menu.table.stop.ingredients");
        assertDrawn("missing", 0, "4,000");
        assertNothingCrafted(d, Map.of("energy", "4000"), List.of());
    }

    @Test void partialBulkAppliesOnlyWhatItMade() {
        Device d = device(2, 3_500);
        storage[0] = stacks.of("COPPER_INGOT", 10);
        click(open(d, ""), 0, ClickType.SHIFT_LEFT);
        assertEquals(List.of("COPPER_INGOT x7", "PAPER#wire x6"), dump());
        assertEquals(500, EnergySpec.stored(d));
        verify(lang, never()).send(any(), any());
    }

    @Test void tierOneRecipesSpendNoEnergy() {
        recipes = new RecipeRegistry(List.of(recipe("rod", 1, 0, new Part("rod", 1), new Part("IRON_INGOT", 1))));
        for (int tier : new int[] {1, 3}) {
            storage = new ItemStack[36];
            storage[0] = stacks.of("IRON_INGOT", 2);
            Device d = device(tier, tier == 1 ? 0 : 500);
            Map<String, String> data = Map.copyOf(d.data);
            click(open(d, ""), 0, ClickType.LEFT);
            assertEquals(List.of("IRON_INGOT x1", "PAPER#rod x1"), dump());
            assertEquals(data, d.data);
            assertFalse(d.dirty);
        }
    }

    @Test void failedCraftChangesNothing() {
        record Case(String message, long stored, Consumer<ItemStack[]> fill) {}
        for (Case c : List.of(
                new Case("menu.table.stop.ingredients", 5000, s -> s[0] = stacks.of("COPPER_INGOT#renamed", 64)),
                new Case("menu.table.stop.energy", 999, s -> s[0] = stacks.of("COPPER_INGOT", 64)),
                new Case("menu.table.stop.space", 5000, s -> {
                    for (int i = 0; i < s.length; i++) s[i] = stacks.of("DIRT", 64);
                    s[0] = stacks.of("COPPER_INGOT", 64);
                }))) {
            storage = new ItemStack[36];
            c.fill().accept(storage);
            Device d = device(2, c.stored());
            List<String> before = dump();
            Map<String, String> data = Map.copyOf(d.data);
            TableMenu menu = open(d, "");
            for (ClickType t : List.of(ClickType.LEFT, ClickType.SHIFT_LEFT)) {
                clearInvocations(lang);
                click(menu, 0, t);
                verify(lang).send(player, c.message());
                assertNothingCrafted(d, data, before);
            }
        }
    }

    @Test void clickRechecksDeviceAccessAndPermission() {
        Map<String, Consumer<Device>> changes = Map.of(
                "ocupado", d -> d.busy = true,
                "recargado", d -> index.put(reloaded(d)),
                "roto", d -> index.remove(d.id),
                "sin acceso", d -> allowed = false);
        storage[0] = stacks.of("COPPER_INGOT", 64);
        List<String> before = dump();
        changes.forEach((name, change) -> {
            allowed = true;
            Device d = device(2, 5000);
            Map<String, String> data = Map.copyOf(d.data);
            TableMenu menu = open(d, "");
            change.accept(d);
            clearInvocations(player, lang);

            click(menu, 0, ClickType.LEFT);

            verify(lang, description(name)).send(player, "menu.device.gone");
            verify(player, description(name)).closeInventory();
            assertNothingCrafted(d, data, before);
        });

        allowed = true;
        Device d = device(2, 5000);
        TableMenu menu = open(d, "");
        assertEquals(List.of("wire"), shown());
        when(player.isPermissionSet("rpgutilities.recipe.wire")).thenReturn(true); // negado: está puesto y no lo tiene
        click(menu, 0, ClickType.LEFT);
        assertNothingCrafted(d, Map.of("energy", "5000"), before);
        assertEquals(List.of(), shown());
    }

    @Test void changedRecipeIsNotCrafted() {
        storage[0] = stacks.of("COPPER_INGOT", 64);
        List<String> before = dump();
        UtilRecipe cheaper = recipe("wire", 2, 1, new Part("wire", 4), new Part("COPPER_INGOT", 1));
        for (List<UtilRecipe> now : List.of(List.of(cheaper), List.<UtilRecipe>of())) {
            recipes = new RecipeRegistry(List.of(WIRE));
            Device d = device(2, 5000);
            TableMenu menu = open(d, "");
            assertEquals(2, top[0].getAmount());
            recipes = new RecipeRegistry(now);

            click(menu, 0, ClickType.SHIFT_LEFT);

            assertNothingCrafted(d, Map.of("energy", "5000"), before);
            assertEquals(now.size(), shown().size());
            if (!now.isEmpty()) assertEquals(4, top[0].getAmount());
        }
    }

    @Test void otherClicksOnARecipeDoNothing() {
        Device d = device(2, 5000);
        storage[0] = stacks.of("COPPER_INGOT", 64);
        List<String> before = dump();
        TableMenu menu = open(d, "");
        assertEquals(List.of("wire"), shown());
        for (ClickType t : ClickType.values()) {
            if (t == ClickType.LEFT || t == ClickType.SHIFT_LEFT) continue;
            click(menu, 0, t);
            assertNothingCrafted(d, Map.of("energy", "5000"), before);
        }
        for (int slot : new int[] {-999, -1, 1, 44, 46, 49}) { // fuera, huecos, relleno y energía
            click(menu, slot, ClickType.LEFT);
            click(menu, slot, ClickType.SHIFT_LEFT);
        }
        assertNothingCrafted(d, Map.of("energy", "5000"), before);
        verify(lang, never()).send(any(), any());
    }

    @Test void deniedRecipesAreHidden() {
        recipes = new RecipeRegistry(List.of(WIRE, recipe("rod", 1, 0, new Part("rod", 1), new Part("IRON_INGOT", 1)),
                recipe("motor", 3, 0, new Part("motor", 1), new Part("IRON_INGOT", 1)),
                recipe("orphan", 1, 0, new Part("gone_device", 1), new Part("IRON_INGOT", 1))));
        when(player.isPermissionSet("rpgutilities.recipe.wire")).thenReturn(true);
        open(device(2, 0), "");
        assertEquals(List.of("rod"), shown(), "ni la negada, ni la T3, ni la que no se puede crear");

        when(player.hasPermission("rpgutilities.recipe.wire")).thenReturn(true);
        open(device(2, 0), "");
        assertEquals(List.of("wire", "rod"), shown());
    }

    @Test void pagesAndSearchShowTheRightRecipes() {
        recipes = new RecipeRegistry(ids(0, 46).stream()
                .map(id -> recipe(id, 1, 0, new Part(id, 1), new Part("IRON_INGOT", 1))).toList());
        storage[0] = stacks.of("IRON_INGOT", 64);
        List<String> before = dump();
        Device d = device(1, 0);
        TableMenu menu = open(d, "");
        assertEquals(ids(0, 45), shown());
        assertNull(buttons.get(top[PREV]));
        assertEquals(Material.ARROW, buttons.get(top[NEXT]));

        click(menu, PREV, ClickType.LEFT); // no hay página anterior
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.DOUBLE_CLICK); // llega además de los clics normales
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.LEFT);
        assertEquals(List.of("r45"), shown());
        assertEquals(Material.ARROW, buttons.get(top[PREV]));
        assertNull(buttons.get(top[NEXT]));
        click(menu, NEXT, ClickType.LEFT);
        assertEquals(List.of("r45"), shown());

        // Buscar o borrar vuelve a la primera página, aunque la actual siga existiendo
        click(menu, SEARCH, ClickType.RIGHT);
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.LEFT);
        click(menu, SEARCH, ClickType.LEFT);
        searchCallback().accept(" R3 ");
        assertEquals(List.of("r3", "r30", "r31", "r32", "r33", "r34", "r35", "r36", "r37", "r38", "r39"), shown());
        // Como componente: lo que se escribe no se interpreta como formato
        verify(lang).component("menu.table.search_current", "query", Component.text("R3"));
        click(menu, SEARCH, ClickType.RIGHT); // borra sin preguntar
        assertEquals(ids(0, 45), shown());
        verify(prompts, times(1)).promptKey(any(), any(), any());

        // Al quitarse recetas, la segunda página deja de existir
        click(menu, NEXT, ClickType.LEFT);
        recipes = new RecipeRegistry(recipes.all().subList(0, 3));
        click(menu, 0, ClickType.LEFT);
        assertEquals(ids(0, 3), shown());
        assertNothingCrafted(d, Map.of(), before);
    }

    @SuppressWarnings("unchecked")
    private Consumer<String> searchCallback() {
        ArgumentCaptor<Consumer<String>> callback = ArgumentCaptor.forClass(Consumer.class);
        verify(prompts).promptKey(eq(player), eq("menu.table.prompt"), callback.capture());
        return callback.getValue();
    }

    @Test void searchAlsoLooksAtTheNameInTheirLanguage() {
        names = s -> stacks.kind(s).endsWith("wire") ? "Hilo de cobre" : "Otra cosa";
        open(device(2, 0), "cobre");
        assertEquals(List.of("wire"), shown());
    }

    @Test void searchLooksAtTheShownName() {
        stacks.setup = (k, s) -> {
            ItemMeta meta = mock(ItemMeta.class);
            when(meta.hasDisplayName()).thenReturn(true);
            when(meta.displayName()).thenReturn(Component.text(k.endsWith("wire") ? "Cable fino" : "Batería"));
            when(s.getItemMeta()).thenReturn(meta);
        };
        recipes = new RecipeRegistry(List.of(WIRE,
                recipe("special", 2, 0, new Part("battery_portable", 1), new Part("IRON_INGOT", 1))));
        open(device(2, 0), "bateria");
        assertEquals(List.of("battery_portable"), shown());
        open(device(2, 0), "FINO wire");
        assertEquals(List.of("wire"), shown());
        open(device(2, 0), "battery_portable"); // el id de lo que fabrica, aunque la receta se llame de otra forma
        assertEquals(List.of("battery_portable"), shown());
    }

    @Test void searchOnlyReopensWhileTheTableIsValid() {
        Map<String, Consumer<Device>> changes = Map.of(
                "desconectado", d -> when(player.isConnected()).thenReturn(false),
                "ocupado", d -> d.busy = true,
                "recargado", d -> index.put(reloaded(d)),
                "sin acceso", d -> allowed = false);
        changes.forEach((name, change) -> {
            when(player.isConnected()).thenReturn(true);
            allowed = true;
            Device d = device(2, 0);
            TableMenu menu = open(d, "");
            clearInvocations(prompts, player, lang);
            click(menu, SEARCH, ClickType.LEFT);
            verify(player, description(name)).closeInventory();
            change.accept(d);

            searchCallback().accept("wire");

            verify(player, never().description(name)).openInventory(any(Inventory.class));
            verify(lang, times(name.equals("desconectado") ? 0 : 1).description(name)).send(player, "menu.device.gone");
        });
    }

    /** Las dos formas de volver; cada una deja la mesa cerrada y devuelve lo que intenta reabrirla. */
    private List<Function<TableMenu, Runnable>> waysBack() {
        return List.of(menu -> {
            clearInvocations(prompts);
            click(menu, SEARCH, ClickType.LEFT);
            Consumer<String> callback = searchCallback();
            return () -> callback.accept("");
        }, menu -> {
            click(menu, ACCESS, ClickType.LEFT);
            AccessMenu access = assertInstanceOf(AccessMenu.class, GUIListener.getActiveGUI(player));
            return () -> back(access);
        });
    }

    private void back(AccessMenu access) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.LEFT);
        when(e.getRawSlot()).thenReturn(22);
        access.handleClick(e);
    }

    /** Muerto, en otro mundo o lejos: no se abre, ni se cierra, ni se avisa, aunque además la mesa ya no valga. */
    @Test void deadOrDistantPlayersDoNotReturnToTheTable() {
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        Map<String, Runnable> changes = Map.of(
                "muerto", () -> when(player.isDead()).thenReturn(true),
                "otro mundo", () -> when(world.getName()).thenReturn("w_nether"),
                "lejos", () -> location = new Location(null, 9.51, 2.5, 3.5));
        List<Function<TableMenu, Runnable>> ways = waysBack();
        for (int w = 0; w < ways.size(); w++) {
            Function<TableMenu, Runnable> way = ways.get(w);
            boolean viaAccess = w == 1; // el menú de acceso, lejos, se cierra él solo al pulsar «Volver»
            for (boolean stillAllowed : new boolean[] {true, false}) {
                changes.forEach((name, change) -> {
                    allowed = true;
                    when(player.isDead()).thenReturn(false);
                    when(world.getName()).thenReturn("w");
                    location = new Location(null, 1.5, 2.5, 3.5);
                    Runnable back = way.apply(open(device(2, 0), ""));
                    Object active = GUIListener.getActiveGUI(player);
                    change.run();
                    allowed = stillAllowed;
                    clearInvocations(player, lang);

                    back.run();

                    verify(player, never().description(name)).openInventory(any(Inventory.class));
                    verify(player, times(viaAccess ? 1 : 0).description(name)).closeInventory();
                    verify(lang, never().description(name)).send(any(), any());
                    assertSame(viaAccess ? null : active, GUIListener.getActiveGUI(player), name);
                });
            }
        }
    }

    /** Tras un /tp con la mesa abierta: el clic la cierra con aviso y no fabrica (antes fabricaba desde lejos). */
    @Test void clickFromOutOfReachClosesWithoutCrafting() {
        Map<String, Runnable> changes = Map.of(
                "muerto", () -> when(player.isDead()).thenReturn(true),
                "otro mundo", () -> when(world.getName()).thenReturn("w_nether"),
                "lejos", () -> location = new Location(null, 1.5, 2.5, 3.5 + 8.01));
        storage[0] = stacks.of("COPPER_INGOT", 64);
        List<String> before = dump();
        changes.forEach((name, change) -> {
            when(player.isDead()).thenReturn(false);
            when(world.getName()).thenReturn("w");
            location = new Location(null, 1.5, 2.5, 3.5);
            Device d = device(2, 5000);
            Map<String, String> data = Map.copyOf(d.data);
            TableMenu menu = open(d, "");
            change.run();
            clearInvocations(player, lang);

            click(menu, 0, ClickType.LEFT);

            verify(lang, description(name)).send(player, "menu.device.too_far");
            verify(player, description(name)).closeInventory();
            assertNothingCrafted(d, data, before);
        });

        when(player.isDead()).thenReturn(false);
        when(world.getName()).thenReturn("w");
        location = new Location(null, 1.5, 2.5, 3.5 + 8); // justo en el borde: sigue valiendo
        click(open(device(2, 5000), ""), 0, ClickType.LEFT);
        assertEquals(List.of("COPPER_INGOT x63", "PAPER#wire x2"), dump());
    }

    /** Hasta 8 bloques justos desde el centro del bloque (1.5, 2.5, 3.5), en línea recta. */
    @Test void returnsFromUpToEightBlocksFromTheBlockCentre() {
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        Map<Location, Boolean> cases = new LinkedHashMap<>();
        for (int sign : new int[] {1, -1}) {
            cases.put(new Location(null, 1.5 + 8 * sign, 2.5, 3.5), true);
            cases.put(new Location(null, 1.5 + 8.01 * sign, 2.5, 3.5), false);
            cases.put(new Location(null, 1.5, 2.5 + 8 * sign, 3.5), true);
            cases.put(new Location(null, 1.5, 2.5 + 8.01 * sign, 3.5), false);
            cases.put(new Location(null, 1.5, 2.5, 3.5 + 8 * sign), true);
            cases.put(new Location(null, 1.5, 2.5, 3.5 + 8.01 * sign), false);
        }
        cases.put(new Location(null, 1.5 + 6, 2.5 + 6, 3.5), false); // menos de 8 en cada eje, pero 8,49 en total
        for (Function<TableMenu, Runnable> way : waysBack()) {
            cases.forEach((at, near) -> {
                location = new Location(null, 1.5, 2.5, 3.5);
                TableMenu menu = open(device(2, 0), "");
                Runnable back = way.apply(menu);
                location = at;
                back.run();
                assertEquals(near, GUIListener.getActiveGUI(player) == menu, at.toVector().toString());
            });
        }
    }

    /**
     * Abrir otra vez el mismo inventario lanza su cierre después de registrar el menú: quedaría abierto y sin
     * registrar, y sus iconos (ítems de verdad) se podrían coger.
     */
    @Test void reopeningTheActiveMenuKeepsItRegistered() {
        TableMenu menu = open(device(2, 5000), "");
        click(menu, SEARCH, ClickType.LEFT);
        assertNull(GUIListener.getActiveGUI(player));
        Consumer<String> callback = searchCallback();
        callback.accept("wire");
        assertSame(menu, GUIListener.getActiveGUI(player));
        clearInvocations(player);

        callback.accept("wire");

        verify(player, never()).openInventory(any(Inventory.class));
        assertSame(topInventory, viewing);
        assertSame(menu, GUIListener.getActiveGUI(player));
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(topInventory);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getWhoClicked()).thenReturn(player);
        when(e.getClickedInventory()).thenReturn(topInventory);
        when(e.getView()).thenReturn(view);
        when(e.getClick()).thenReturn(ClickType.NUMBER_KEY);
        listener.onInventoryClick(e);
        verify(e).setCancelled(true);
    }

    @Test void returningFromAccessKeepsPageAndSearch() {
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        recipes = new RecipeRegistry(IntStream.range(0, 55).mapToObj(i -> i < 5 ? "other" + i : "part" + (i - 5))
                .map(id -> recipe(id, 1, 0, new Part(id, 1), new Part("IRON_INGOT", 1))).toList());
        TableMenu menu = open(device(1, 0), "part");
        click(menu, NEXT, ClickType.LEFT);
        // Sin la búsqueda, la segunda página empezaría en part40; sin la página, se vería desde part0
        List<String> second = List.of("part45", "part46", "part47", "part48", "part49");
        assertEquals(second, shown());

        click(menu, ACCESS, ClickType.LEFT);
        back(assertInstanceOf(AccessMenu.class, GUIListener.getActiveGUI(player)));

        assertInstanceOf(TableMenu.class, GUIListener.getActiveGUI(player));
        assertEquals(second, shown());
    }

    @Test void iconShowsIngredientsCostAndHint() {
        stacks.setup = (k, s) -> {
            ItemMeta meta = mock(ItemMeta.class);
            if (k.endsWith("gear")) {
                when(meta.hasDisplayName()).thenReturn(true);
                when(meta.displayName()).thenReturn(Component.text("Engranaje"));
            } else if (k.endsWith("rod")) {
                when(meta.hasItemName()).thenReturn(true);
                when(meta.itemName()).thenReturn(Component.text("Varilla"));
            }
            when(s.getItemMeta()).thenReturn(meta);
            when(s.translationKey()).thenReturn("vanilla." + k);
        };
        recipes = new RecipeRegistry(List.of(
                recipe("motor", 2, 1500, new Part("motor", 3), new Part("gear", 2), new Part("rod", 1),
                        new Part("IRON_INGOT", 70), new Part("gone_dust", 1)),
                recipe("screw", 1, 0, new Part("screw", 4), new Part("IRON_INGOT", 1))));
        storage[0] = stacks.of("IRON_INGOT", 64);
        storage[20] = stacks.of("IRON_INGOT", 6);
        storage[5] = stacks.of("PAPER#gear", 1);
        open(device(2, 0), "");

        assertEquals(3, top[0].getAmount());
        assertEquals(List.of("menu.table.missing item Engranaje have 1 need 2",
                "menu.table.missing item Varilla have 0 need 1",
                "menu.table.have item vanilla.IRON_INGOT have 70 need 70",
                "menu.table.missing item gone_dust have 0 need 1",
                "menu.table.cost energy 1,500", "menu.table.hint"), lore(top[0]));
        assertEquals(List.of("menu.table.have item vanilla.IRON_INGOT have 70 need 1", "menu.table.hint"),
                lore(top[1]));
        verify(playerInventory, times(1)).getStorageContents(); // una lectura por redibujado
    }

    @SuppressWarnings("unchecked")
    private static List<String> lore(ItemStack icon) {
        ArgumentCaptor<List<Component>> lore = ArgumentCaptor.forClass(List.class);
        verify(icon).lore(lore.capture());
        return lore.getValue().stream().map(TableMenuTest::plain).toList();
    }

    @Test void refreshEnergyOnlyRedrawsItsSlot() {
        Device d = device(2, 2500);
        TableMenu menu = open(d, "");
        assertEquals("menu.device.energy stored 2,500 capacity 100,000", texts.get(top[ENERGY]));
        ItemStack[] before = top.clone();
        clearInvocations(topInventory, playerInventory);
        d.data.put("energy", "3000");

        menu.refreshEnergy();

        verify(topInventory, times(1)).setItem(anyInt(), any());
        verify(topInventory, never()).clear();
        verifyNoInteractions(playerInventory);
        assertEquals("menu.device.energy stored 3,000 capacity 100,000", texts.get(top[ENERGY]));
        before[ENERGY] = top[ENERGY];
        assertArrayEquals(before, top);

        d.busy = true;
        menu.refreshEnergy();
        verify(topInventory, times(1)).setItem(anyInt(), any());

        TableMenu basic = open(device(1, 0), "");
        assertEquals("menu.table.no_energy", texts.get(top[ENERGY]));
        clearInvocations(topInventory);
        basic.refreshEnergy();
        verifyNoInteractions(topInventory);
    }

    @Test void accessButtonOnlyForWhoCanChangeItAndReturnsToAValidTable() {
        Device d = device(2, 0);
        TableMenu menu = open(d, "");
        assertNull(buttons.get(top[ACCESS]));
        click(menu, ACCESS, ClickType.LEFT);
        assertSame(menu, GUIListener.getActiveGUI(player));

        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        menu = open(d, "");
        assertEquals(Material.LEVER, buttons.get(top[ACCESS]));
        click(menu, ACCESS, ClickType.LEFT);
        AccessMenu access = assertInstanceOf(AccessMenu.class, GUIListener.getActiveGUI(player));
        assertSame(d, access.device());
        back(access);
        assertInstanceOf(TableMenu.class, GUIListener.getActiveGUI(player));

        // Un administrador sin bypass la pasó a PRIVATE: ya no puede volver
        click(menu, ACCESS, ClickType.LEFT);
        access = assertInstanceOf(AccessMenu.class, GUIListener.getActiveGUI(player));
        allowed = false;
        clearInvocations(player, lang);
        back(access);
        verify(player).closeInventory();
        verify(player, never()).openInventory(any(Inventory.class));
        verify(lang).send(player, "menu.device.gone");
    }

    /** El cierre, la salida y el refresco de energía miran DeviceGui: los tres menús tienen que serlo. */
    @Test void everyDeviceMenuIsADeviceGui() {
        for (Class<?> c : List.of(DeviceMenu.class, AccessMenu.class, TableMenu.class)) {
            assertTrue(DeviceGui.class.isAssignableFrom(c), c.getSimpleName());
        }
    }

    /** Los clics en el inventario del jugador los cancela GUIListener; aquí no hacen nada más. */
    @Test void playerInventoryClicksDoNothing() {
        TableMenu menu = open(device(2, 5000), "");
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        clearInvocations(playerInventory, lang);
        menu.handlePlayerInventoryClick(e);
        verifyNoInteractions(e, playerInventory, lang);
    }
}
