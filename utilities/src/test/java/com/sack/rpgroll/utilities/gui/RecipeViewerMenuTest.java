package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * El visor básico con inventarios falsos: {@code top} es lo que se ve en el menú. Un texto del idioma es aquí su clave
 * seguida de sus valores. Los iconos son ítems de verdad: lo que importa es que ningún clic los deje salir.
 */
class RecipeViewerMenuTest {
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int STATION = 23;
    private static final int OUTPUT = 25;
    private static final int PREV = 45;
    private static final int SEARCH = 49; // en la ficha es «volver»
    private static final int BACK = 49;
    private static final int NEXT = 53;
    private static final UtilRecipe GEAR = recipe("gear", 1, 0, new Part("gear", 1), new Part("IRON_INGOT", 2));
    private static final UtilRecipe MOTOR = recipe("motor", 2, 1500, new Part("motor", 1), new Part("gear", 2),
            new Part("IRON_INGOT", 1));

    private final FakeStacks stacks = new FakeStacks();
    /** Ids de Utilities que dejan de poder crearse con el menú abierto. */
    private final java.util.Set<String> broken = new java.util.HashSet<>();
    private final RecipeItems items = new RecipeItems(
            id -> id.startsWith("gone") || broken.contains(id) ? Optional.empty() : Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> false, m -> stacks.of(m.name(), 1), stacks);
    private final Map<Inventory, ItemStack[]> contents = new HashMap<>();
    private final Map<ItemStack, Material> buttons = new IdentityHashMap<>();
    private final Map<ItemStack, String> texts = new IdentityHashMap<>();
    private final Map<ItemStack, List<String>> lores = new IdentityHashMap<>();
    private final Map<ItemStack, ItemStack> copies = new IdentityHashMap<>();
    private final List<String> stationAsks = new ArrayList<>();
    private final GUIListener listener = new GUIListener(mock(Plugin.class));
    private final Player player = mock(Player.class);
    private final PlayerInventory playerInventory = mock(PlayerInventory.class);
    private final ChatPromptManager prompts = mock(ChatPromptManager.class);
    private final LangManager lang = mock(LangManager.class, inv -> switch (inv.getMethod().getName()) {
        case "raw" -> text(inv.getArguments());
        case "component" -> Component.text(text(inv.getArguments()));
        default -> null;
    });
    private Inventory topInventory;
    private ItemStack[] top;
    private Inventory viewing;
    private RecipeRegistry recipes = new RecipeRegistry(List.of(GEAR, MOTOR));
    /** Lo que devuelve la función de estaciones; null hasta que una prueba lo cambie por su propio ítem. */
    private java.util.function.Function<String, ItemStack> stationIcon = this::stationStack;
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ItemBuilder> fillers;
    /** Lo que dibuja el relleno: reconocible, para distinguir una casilla vacía de una con relleno. */
    private final ItemStack filler = mock(ItemStack.class);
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
        fillers.when(ItemBuilder::createFiller).thenReturn(filler);
        builders = mockConstruction(ItemBuilder.class, withSettings().defaultAnswer(RETURNS_SELF), (b, ctx) -> {
            ItemStack built = mock(ItemStack.class);
            when(built.getAmount()).thenReturn(1);
            buttons.put(built, (Material) ctx.arguments().get(0));
            when(b.setName(any())).thenAnswer(i -> {
                texts.put(built, plain(i.getArgument(0)));
                return b;
            });
            when(b.setLore(anyList())).thenAnswer(i -> {
                List<Component> lines = i.getArgument(0);
                lores.put(built, lines.stream().map(RecipeViewerMenuTest::plain).toList());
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
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isConnected()).thenReturn(true);
        when(player.getInventory()).thenReturn(playerInventory);
        stacks.setup = this::fake;
    }

    /** Lo mínimo de cada pila falsa: su traducción y si está vacía (el visor lo pregunta con isEmpty). */
    private void fake(String k, ItemStack s) {
        when(s.translationKey()).thenReturn("vanilla." + k);
        boolean empty = s.getAmount() <= 0;
        when(s.isEmpty()).thenReturn(empty);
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

    /** Un ítem de estación que se puede clonar: el visor nunca debe tocar el original. */
    private ItemStack stationStack(String id) {
        stationAsks.add(id);
        ItemStack original = mock(ItemStack.class);
        ItemStack copy = mock(ItemStack.class);
        when(original.getAmount()).thenReturn(1);
        when(copy.getAmount()).thenReturn(1);
        when(original.clone()).thenReturn(copy);
        copies.put(original, copy);
        return original;
    }

    private Function<ItemStack, String> names = s -> "";

    private RecipeViewerMenu open(String query) {
        RecipeViewerMenu menu = new RecipeViewerMenu(player, lang, () -> recipes, items, id -> stationIcon.apply(id),
                r -> r.ticks() > 0 ? List.of(Component.text("nota de " + r.id())) : List.of(), prompts, names, query);
        menu.open();
        return menu;
    }

    private void click(RecipeViewerMenu menu, int slot, ClickType type) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(type);
        when(e.getRawSlot()).thenReturn(slot);
        menu.handleClick(e);
        verify(e).setCancelled(true);
    }

    private static String kind(ItemStack s, FakeStacks stacks) {
        String k = stacks.kind(s);
        return k == null || !k.startsWith("PAPER#") ? k : k.substring(6);
    }

    private String at(int slot) {
        return kind(top[slot], stacks);
    }

    /** Las salidas del catálogo, por su icono. */
    private List<String> shown() {
        return Arrays.stream(top, 0, 45).map(s -> kind(s, stacks)).filter(k -> k != null).toList();
    }

    /** Las casillas de la rejilla que no llevan ingrediente están vacías de verdad (null), no con relleno. */
    private void assertGridEmptyExcept(int... drawn) {
        for (int i = 0; i < GRID.length; i++) {
            int slot = GRID[i];
            if (!java.util.stream.IntStream.of(drawn).anyMatch(d -> d == slot)) {
                assertNull(top[slot], "casilla " + slot + " de la rejilla");
            }
        }
        for (int slot : new int[] {0, 9, 13, 22, 24, 26, 44, 46}) {
            assertSame(filler, top[slot], "el relleno sigue fuera de la rejilla: " + slot);
        }
    }

    private List<String> grid() {
        return Arrays.stream(GRID).mapToObj(this::at).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<String> loreOfItem(ItemStack icon) {
        ArgumentCaptor<List<Component>> lore = ArgumentCaptor.forClass(List.class);
        verify(icon, atLeastOnce()).lore(lore.capture());
        return lore.getValue().stream().map(RecipeViewerMenuTest::plain).toList();
    }

    private static List<String> ids(int from, int to) {
        return IntStream.range(from, to).mapToObj(i -> "r" + i).toList();
    }

    private static UtilRecipe single(String id) {
        return recipe(id, 1, 0, new Part(id, 1), new Part("IRON_INGOT", 1));
    }

    @SuppressWarnings("unchecked")
    private Consumer<String> searchCallback() {
        ArgumentCaptor<Consumer<String>> callback = ArgumentCaptor.forClass(Consumer.class);
        verify(prompts).promptKey(eq(player), eq("menu.table.prompt"), callback.capture());
        return callback.getValue();
    }

    // ---- catálogo ----

    @Test void catalogShowsEachOutputOnce() {
        recipes = new RecipeRegistry(List.of(GEAR, recipe("gear_alt", 1, 0, new Part("gear", 3),
                new Part("COPPER_INGOT", 1)), MOTOR));
        open("");
        assertEquals(List.of("gear", "motor"), shown());
        assertEquals(List.of("menu.recipes.hint"), loreOfItem(top[0]));
        assertNull(top[2]);
    }

    @Test void catalogHidesDeniedRecipes() {
        recipes = new RecipeRegistry(List.of(GEAR, single("wire"), MOTOR,
                recipe("gear_alt", 2, 0, new Part("gear", 1), new Part("COPPER_INGOT", 1)),
                recipe("orphan", 1, 0, new Part("gone_device", 1), new Part("IRON_INGOT", 1))));
        when(player.isPermissionSet("rpgutilities.recipe.wire")).thenReturn(true);
        when(player.isPermissionSet("rpgutilities.recipe.gear")).thenReturn(true);
        open("");
        // wire está negada; gear lo hace además gear_alt, que sí se permite (y va después de motor en el registro);
        // la huérfana no se puede crear
        assertEquals(List.of("motor", "gear"), shown());

        when(player.isPermissionSet("rpgutilities.recipe.gear_alt")).thenReturn(true);
        open("");
        assertEquals(List.of("motor"), shown());
    }

    @Test void searchAlsoLooksAtTheNameInTheirLanguage() {
        names = s -> stacks.kind(s).endsWith("gear") ? "Rueda dentada" : "Otra cosa";
        open("rueda");
        assertEquals(List.of("gear"), shown());
    }

    @Test void searchLooksAtTheShownNameAndKeepsTheTextAsText() {
        stacks.setup = (k, s) -> {
            fake(k, s);
            var meta = mock(org.bukkit.inventory.meta.ItemMeta.class);
            when(meta.hasDisplayName()).thenReturn(true);
            when(meta.displayName()).thenReturn(Component.text(k.endsWith("gear") ? "Engranaje" : "Motor"));
            when(s.getItemMeta()).thenReturn(meta);
        };
        open("ENGRANAJE");
        assertEquals(List.of("gear"), shown());
        open("motor");
        assertEquals(List.of("motor"), shown());
        verify(lang).component("menu.table.search_current", "query", Component.text("ENGRANAJE"));
    }

    @Test void searchButtonLeftAsksAndRightClears() {
        recipes = new RecipeRegistry(IntStream.range(0, 12).mapToObj(i -> single("r" + i)).toList());
        RecipeViewerMenu menu = open("r1");
        assertEquals(List.of("r1", "r10", "r11"), shown());
        click(menu, SEARCH, ClickType.RIGHT);
        assertEquals(ids(0, 12), shown());
        verify(prompts, never()).promptKey(any(), any(), any());

        click(menu, SEARCH, ClickType.LEFT);
        searchCallback().accept("  r7 ");
        assertEquals(List.of("r7"), shown());
        verify(lang).component("menu.table.search_current", "query", Component.text("r7"));
    }

    @Test void pagesClampWhenTheResultsShrink() {
        recipes = new RecipeRegistry(ids(0, 46).stream().map(RecipeViewerMenuTest::single).toList());
        RecipeViewerMenu menu = open("");
        assertEquals(ids(0, 45), shown());
        assertSame(filler, top[PREV]);
        assertEquals(Material.ARROW, buttons.get(top[NEXT]));

        click(menu, PREV, ClickType.LEFT); // no hay página anterior
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.LEFT);
        assertEquals(List.of("r45"), shown());
        assertEquals(Material.ARROW, buttons.get(top[PREV]));
        assertSame(filler, top[NEXT]);

        recipes = new RecipeRegistry(recipes.all().subList(0, 3));
        click(menu, NEXT, ClickType.LEFT); // ya no hay segunda página: se recorta a la última
        assertEquals(ids(0, 3), shown());
    }

    @Test void onlyLeftAndRightDoAnything() {
        recipes = new RecipeRegistry(ids(0, 46).stream().map(RecipeViewerMenuTest::single).toList());
        RecipeViewerMenu menu = open("");
        for (ClickType t : ClickType.values()) {
            if (t == ClickType.LEFT || t == ClickType.RIGHT) continue;
            for (int slot : new int[] {0, NEXT, SEARCH}) click(menu, slot, t);
        }
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.RIGHT); // los botones de página son solo del clic izquierdo
        assertEquals(ids(0, 45), shown());
        verify(prompts, never()).promptKey(any(), any(), any());
        verify(lang, never()).send(any(), any());

        click(menu, 0, ClickType.SHIFT_LEFT);
        click(menu, 0, ClickType.DOUBLE_CLICK);
        assertEquals(Material.COMPASS, buttons.get(top[SEARCH]), "sigue el catálogo");
        assertEquals(ids(0, 45), shown());
        click(menu, NEXT, ClickType.LEFT);
        click(menu, 0, ClickType.LEFT);
        click(menu, BACK, ClickType.RIGHT); // en la ficha tampoco sirve el derecho
        assertEquals("r45", at(OUTPUT));
        click(menu, NEXT, ClickType.SHIFT_LEFT);
        click(menu, 0, ClickType.NUMBER_KEY);
        assertEquals("r45", at(OUTPUT));
    }

    // ---- ficha ----

    @Test void leftShowsHowToMakeAndRightShowsUses() {
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals("gear", at(OUTPUT));
        assertEquals(Arrays.asList("IRON_INGOT", null, null, null, null, null, null, null, null), grid());
        assertGridEmptyExcept(GRID[0]);
        assertEquals(2, top[GRID[0]].getAmount());

        click(menu, BACK, ClickType.LEFT);
        assertEquals(List.of("gear", "motor"), shown());
        click(menu, 0, ClickType.RIGHT); // para qué sirve gear: motor
        assertEquals("motor", at(OUTPUT));
        assertEquals(List.of("gear", "IRON_INGOT"), grid().subList(0, 2));
        assertGridEmptyExcept(GRID[0], GRID[1]);
        assertEquals(2, top[GRID[0]].getAmount());

        click(menu, BACK, ClickType.LEFT);
        click(menu, 0, ClickType.LEFT);
        verify(lang, never()).send(any(), any());
        click(menu, GRID[0], ClickType.RIGHT); // usos de IRON_INGOT: gear y motor
        assertEquals("gear", at(OUTPUT));
        assertEquals("menu.recipes.counter n 1 total 2", stationLore().get(1));

        click(menu, GRID[0], ClickType.LEFT); // cómo se hace IRON_INGOT: nada lo hace
        verify(lang).send(player, "menu.recipes.none");
        assertEquals("gear", at(OUTPUT), "no cambia de vista");
        assertEquals(Arrays.asList("IRON_INGOT", null, null, null, null, null, null, null, null), grid());
        assertGridEmptyExcept(GRID[0]);
    }

    @Test void outputOpensItsOwnSheet() {
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.RIGHT); // usos de gear: motor
        click(menu, OUTPUT, ClickType.RIGHT); // motor no sirve para nada
        verify(lang).send(player, "menu.recipes.none");
        assertEquals("motor", at(OUTPUT));
        click(menu, OUTPUT, ClickType.LEFT);
        assertEquals("motor", at(OUTPUT));
        click(menu, STATION, ClickType.LEFT);
        verify(lang, times(1)).send(any(), any());
    }

    @Test void detailKeepsTheGridOfShapedRecipes() {
        UtilRecipe table = FirstTableRecipe.recipe();
        UtilRecipe gaps = new UtilRecipe("cross", UtilRecipe.CRAFTING, 0, 3, List.of(new Part("IRON_INGOT", 1),
                Part.EMPTY, new Part("IRON_INGOT", 1), Part.EMPTY, new Part("COPPER_INGOT", 1), Part.EMPTY,
                new Part("IRON_INGOT", 1), Part.EMPTY, new Part("IRON_INGOT", 1)), new Part("cross", 1), 0);
        recipes = new RecipeRegistry(List.of(table, gaps, GEAR));
        RecipeViewerMenu menu = open("");

        click(menu, 0, ClickType.LEFT);
        assertEquals(List.of("COPPER_INGOT", "IRON_INGOT", "COPPER_INGOT", "COPPER_INGOT", "CRAFTING_TABLE",
                "COPPER_INGOT", "STONE", "STONE", "STONE"), grid());
        assertGridEmptyExcept(GRID);
        assertEquals(TableType.id(1), at(OUTPUT));

        click(menu, BACK, ClickType.LEFT);
        click(menu, 1, ClickType.LEFT);
        assertEquals(Arrays.asList("IRON_INGOT", null, "IRON_INGOT", null, "COPPER_INGOT", null, "IRON_INGOT", null,
                "IRON_INGOT"), grid());
        assertGridEmptyExcept(GRID[0], GRID[2], GRID[4], GRID[6], GRID[8]);
        // Un hueco no es clicable
        click(menu, GRID[1], ClickType.LEFT);
        click(menu, GRID[1], ClickType.RIGHT);
        verify(lang, never()).send(any(), any());
        assertEquals("cross", at(OUTPUT));

        click(menu, BACK, ClickType.LEFT);
        click(menu, 2, ClickType.LEFT); // sin orden: de izquierda a derecha desde la primera casilla
        assertEquals("IRON_INGOT", at(GRID[0]));
        assertGridEmptyExcept(GRID[0]);
    }

    @Test void unorderedInputsFillTheGridFromTheLeft() {
        UtilRecipe six = recipe("six", 1, 0, new Part("six", 1), new Part("IRON_INGOT", 1), new Part("COPPER_INGOT", 1),
                new Part("STONE", 1), new Part("gear", 1), new Part("DIRT", 1), new Part("SAND", 1));
        recipes = new RecipeRegistry(List.of(six));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals(Arrays.asList("IRON_INGOT", "COPPER_INGOT", "STONE", "gear", "DIRT", "SAND", null, null, null),
                grid());
        assertGridEmptyExcept(GRID[0], GRID[1], GRID[2], GRID[3], GRID[4], GRID[5]);
    }

    @Test void missingIngredientIconIsAnEmptyUnclickableSlot() {
        recipes = new RecipeRegistry(List.of(recipe("mix", 1, 0, new Part("mix", 1), new Part("gone_dust", 1),
                new Part("IRON_INGOT", 1))));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals(Arrays.asList(null, "IRON_INGOT", null, null, null, null, null, null, null), grid());
        assertGridEmptyExcept(GRID[1]);
        click(menu, GRID[0], ClickType.LEFT);
        click(menu, GRID[0], ClickType.RIGHT);
        verify(lang, never()).send(any(), any());
        assertEquals("mix", at(OUTPUT));
    }

    @Test void detailSkipsRecipesWhoseOutputCannotBeCreated() {
        recipes = new RecipeRegistry(List.of(GEAR, recipe("orphan", 1, 0, new Part("gone_device", 1),
                new Part("IRON_INGOT", 1)), MOTOR));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        click(menu, GRID[0], ClickType.RIGHT); // usos de IRON_INGOT: gear, la huérfana y motor
        assertEquals("menu.recipes.counter n 1 total 2", stationLore().get(1));
        click(menu, NEXT, ClickType.LEFT);
        assertEquals("motor", at(OUTPUT));
        assertSame(filler, top[NEXT]);
    }

    @Test void arrowsMoveBetweenRecipesAndTheCounterFollowsThePositionById() {
        UtilRecipe alt = recipe("gear_alt", 1, 0, new Part("gear", 3), new Part("COPPER_INGOT", 1));
        recipes = new RecipeRegistry(List.of(GEAR, alt));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertSame(filler, top[PREV]);
        assertEquals(Material.ARROW, buttons.get(top[NEXT]));
        assertEquals("IRON_INGOT", at(GRID[0]));

        // Entran recetas antes de la que se ve: la posición se busca por su id, no se queda en el número
        recipes = new RecipeRegistry(List.of(recipe("gear_first", 1, 0, new Part("gear", 1), new Part("SAND", 1)),
                GEAR, alt));
        click(menu, NEXT, ClickType.LEFT);
        assertEquals("COPPER_INGOT", at(GRID[0]));
        assertEquals(3, top[OUTPUT].getAmount());
        assertSame(filler, top[NEXT]);
        assertEquals("menu.recipes.counter n 3 total 3", stationLore().get(1));

        click(menu, PREV, ClickType.LEFT);
        click(menu, PREV, ClickType.LEFT);
        assertEquals("SAND", at(GRID[0]));
    }

    private List<String> stationLore() {
        return loreOfItem(top[STATION]);
    }

    @Test void stationShowsTierEnergyAndCounterForOurTables() {
        RecipeViewerMenu menu = open("");
        click(menu, 1, ClickType.LEFT);
        assertEquals(List.of(TableType.id(2)), stationAsks);
        assertEquals(List.of("menu.recipes.tier tier 2", "menu.table.cost energy 1,500",
                "menu.recipes.counter n 1 total 1"), stationLore());
        ItemStack original = copies.keySet().iterator().next();
        verify(original, never()).lore(any());
        assertSame(copies.get(original), top[STATION]);

        click(menu, BACK, ClickType.LEFT);
        click(menu, 0, ClickType.LEFT); // sin energía: sin su línea
        assertEquals(List.of("menu.recipes.tier tier 1", "menu.recipes.counter n 1 total 1"), stationLore());
    }

    @Test void viewerShowsMachineTime() {
        recipes = new RecipeRegistry(List.of(machine("mill/a", "a", 100), machine("mill/b", "b", 50)));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals(List.of("mill"), stationAsks);
        assertEquals(List.of("menu.recipes.tier tier 2", "menu.table.cost energy 1,500", "recipe_viewer.time seconds 5",
                "nota de mill/a", "menu.recipes.counter n 1 total 1"), stationLore());

        click(menu, BACK, ClickType.LEFT);
        click(menu, 1, ClickType.LEFT);
        assertEquals("recipe_viewer.time seconds 2.5", stationLore().get(2));
    }

    private static UtilRecipe machine(String id, String output, int ticks) {
        return new UtilRecipe(id, "mill", 2, 0, List.of(new Part("IRON_INGOT", 1)), new Part(output, 1), 1500, ticks);
    }

    @Test void vanillaStationIsTheCraftingTableWithOnlyTheCounter() {
        recipes = new RecipeRegistry(List.of(FirstTableRecipe.recipe()));
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals(Material.CRAFTING_TABLE, buttons.get(top[STATION]));
        assertEquals(List.of("menu.recipes.counter n 1 total 1"), stationLore());
        assertTrue(stationAsks.isEmpty());
    }

    @Test void stationFallsBackWhenTheIconIsMissing() {
        for (ItemStack bad : new ItemStack[] {null, stacks.air()}) {
            stationIcon = id -> bad;
            RecipeViewerMenu menu = open("");
            click(menu, 1, ClickType.LEFT);
            assertEquals(Material.CRAFTING_TABLE, buttons.get(top[STATION]));
            assertEquals("device." + TableType.id(2) + ".name", texts.get(top[STATION]));
            assertEquals(List.of("menu.recipes.tier tier 2", "menu.table.cost energy 1,500",
                    "menu.recipes.counter n 1 total 1"), stationLore());
        }
    }

    @Test void backButtonNamesTheKeyAndTheMode() {
        RecipeViewerMenu menu = open("");
        click(menu, 0, ClickType.LEFT);
        assertEquals("menu.recipes.back", texts.get(top[BACK]));
        assertEquals(List.of("menu.recipes.mode_make item vanilla.PAPER#gear"), lores.get(top[BACK]));
        click(menu, BACK, ClickType.LEFT);
        click(menu, 0, ClickType.RIGHT);
        assertEquals(List.of("menu.recipes.mode_uses item vanilla.PAPER#gear"), lores.get(top[BACK]));
    }

    @Test void backRestoresPageAndSearch() {
        recipes = new RecipeRegistry(IntStream.range(0, 55).mapToObj(i -> i < 5 ? "other" + i : "part" + (i - 5))
                .map(RecipeViewerMenuTest::single).toList());
        RecipeViewerMenu menu = open("part");
        click(menu, NEXT, ClickType.LEFT);
        // Sin la búsqueda, la segunda página empezaría en part40; sin la página, se vería desde part0
        List<String> second = List.of("part45", "part46", "part47", "part48", "part49");
        assertEquals(second, shown());

        click(menu, 0, ClickType.LEFT);
        assertEquals("part45", at(OUTPUT));
        click(menu, BACK, ClickType.LEFT);

        assertEquals(second, shown());
        verify(player, times(1)).openInventory(any(Inventory.class)); // la misma ventana todo el rato
    }

    @Test void catalogClicksUseTheKeySavedWhenDrawn() {
        RecipeViewerMenu menu = open("");
        assertEquals(List.of("gear", "motor"), shown());
        recipes = new RecipeRegistry(List.of(MOTOR, GEAR)); // la casilla 0 ya no sería gear
        click(menu, 0, ClickType.LEFT);
        assertEquals("gear", at(OUTPUT));
    }

    @Test void removedRecipeReturnsToCatalog() {
        UtilRecipe cheaper = recipe("gear", 1, 0, new Part("gear", 1), new Part("IRON_INGOT", 1));
        UtilRecipe other = single("other");
        record Change(String name, RecipeRegistry registry, boolean denied, List<String> catalog) {}
        for (Change c : List.of(
                new Change("quitada", new RecipeRegistry(List.of(other)), false, List.of("other")),
                new Change("cambiada", new RecipeRegistry(List.of(cheaper, other)), false, List.of("gear", "other")),
                new Change("negada", new RecipeRegistry(List.of(GEAR, other)), true, List.of("other")))) {
            for (int action : new int[] {GRID[0], NEXT, PREV, BACK, OUTPUT, STATION}) {
                recipes = new RecipeRegistry(List.of(GEAR, other));
                when(player.isPermissionSet(anyString())).thenReturn(false);
                RecipeViewerMenu menu = open("");
                click(menu, 0, ClickType.LEFT);
                assertEquals("gear", at(OUTPUT), c.name());
                clearInvocations(lang);
                recipes = c.registry();
                if (c.denied()) when(player.isPermissionSet("rpgutilities.recipe.gear")).thenReturn(true);

                click(menu, action, ClickType.LEFT);
                click(menu, action, ClickType.RIGHT);

                assertNull(top[OUTPUT], c.name() + " " + action);
                assertEquals(c.catalog(), shown(), c.name() + " " + action);
                verify(lang, never()).send(any(), any());
            }
        }
    }

    /** El clic llega por el oyente de verdad, que lo pasa al menú; el menú es quien lo cancela. */
    private void listenerClick(int slot, ClickType type) {
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(topInventory);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getWhoClicked()).thenReturn(player);
        when(e.getClickedInventory()).thenReturn(topInventory);
        when(e.getView()).thenReturn(view);
        when(e.getClick()).thenReturn(type);
        when(e.getRawSlot()).thenReturn(slot);
        listener.onInventoryClick(e);
        verify(e, description(type + " en " + slot)).setCancelled(true);
    }

    @Test void everyClickIsCancelled() {
        recipes = new RecipeRegistry(ids(0, 46).stream().map(RecipeViewerMenuTest::single).toList());
        for (boolean detail : new boolean[] {false, true}) {
            for (ClickType type : ClickType.values()) {
                for (int slot : new int[] {-999, -1, 0, 10, 23, 25, 30, 44, 45, 49, 53, 54, 80}) {
                    // Un menú nuevo en la vista que toca: así ningún clic anterior cambia de vista a este
                    RecipeViewerMenu menu = open("");
                    if (detail) click(menu, 0, ClickType.LEFT);
                    assertEquals(detail ? "r0" : "r25", at(OUTPUT));
                    listenerClick(slot, type);
                }
            }
        }
        verifyNoInteractions(playerInventory);
    }

    /** Una salida que deja de poder crearse con la ficha abierta ya no vale, aunque la receta siga igual. */
    @Test void outputWithoutIconReturnsToCatalog() {
        UtilRecipe other = single("other");
        for (int action : new int[] {GRID[0], NEXT, PREV, BACK, OUTPUT, STATION}) {
            broken.clear();
            recipes = new RecipeRegistry(List.of(GEAR, other));
            RecipeViewerMenu menu = open("");
            click(menu, 0, ClickType.LEFT);
            assertEquals("gear", at(OUTPUT));
            clearInvocations(lang);
            broken.add("gear"); // la misma receta; su salida ya no se puede crear

            click(menu, action, ClickType.LEFT);
            click(menu, action, ClickType.RIGHT);

            assertNull(top[OUTPUT], "action " + action);
            assertEquals(List.of("other"), shown(), "action " + action);
            verify(lang, never()).send(any(), any());
        }
    }

    // ---- volver del chat ----

    @Test void reopeningTheActiveMenuKeepsItRegistered() {
        RecipeViewerMenu menu = open("");
        click(menu, SEARCH, ClickType.LEFT);
        assertNull(GUIListener.getActiveGUI(player));
        Consumer<String> callback = searchCallback();
        callback.accept("gear");
        assertSame(menu, GUIListener.getActiveGUI(player));
        clearInvocations(player);

        callback.accept("gear");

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

    @Test void searchOnlyReopensForAConnectedLivingPlayer() {
        Map<String, Runnable> changes = Map.of(
                "desconectado", () -> when(player.isConnected()).thenReturn(false),
                "muerto", () -> when(player.isDead()).thenReturn(true));
        changes.forEach((name, change) -> {
            when(player.isConnected()).thenReturn(true);
            when(player.isDead()).thenReturn(false);
            RecipeViewerMenu menu = open("");
            clearInvocations(prompts, player, lang);
            click(menu, SEARCH, ClickType.LEFT);
            Consumer<String> callback = searchCallback();
            change.run();

            callback.accept("gear");

            verify(player, never().description(name)).openInventory(any(Inventory.class));
            verify(lang, never().description(name)).send(any(), any());
        });
    }

    @Test void searchTextReachesTheCatalogWhenItReopens() {
        RecipeViewerMenu menu = open("");
        click(menu, SEARCH, ClickType.LEFT);
        searchCallback().accept("motor");
        assertSame(menu, GUIListener.getActiveGUI(player));
        assertEquals(List.of("motor"), shown());
    }

    // ---- fluidos ----

    /** Lo que solo da un líquido sale en el catálogo con su icono, y desde él se llega a lo que lo gasta. */
    @Test void fluidRecipesAreShown() {
        UtilRecipe distill = new UtilRecipe("distiller/water", "distiller", 2, 0, List.of(), Part.EMPTY, 2000, 100,
                Map.of("water", 1000L), Map.of("distilled_water", 1000L), Map.of(), List.of());
        UtilRecipe purify = new UtilRecipe("purifier/iron", "purifier", 3, 0, List.of(new Part("RAW_IRON", 1)),
                new Part("dust_iron", 3), 2000, 100, Map.of("distilled_water", 1000L), Map.of(), Map.of(), List.of());
        recipes = new RecipeRegistry(List.of(distill, purify));
        RecipeViewerMenu menu = open("");
        assertEquals(List.of("fluid:distilled_water", "dust_iron"), shown());
        click(menu, 0, ClickType.LEFT);
        assertEquals("fluid:water", at(GRID[0]));
        assertEquals("fluid:distilled_water", at(OUTPUT));
        assertTrue(loreOfItem(top[STATION]).contains("nota de distiller/water"));
        click(menu, OUTPUT, ClickType.RIGHT);
        assertEquals(List.of("RAW_IRON", "fluid:distilled_water"), grid().subList(0, 2));
        assertEquals("dust_iron", at(OUTPUT));
    }
}
