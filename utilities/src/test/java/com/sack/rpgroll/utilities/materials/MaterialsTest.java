package com.sack.rpgroll.utilities.materials;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import io.papermc.paper.event.player.PlayerTradeEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.block.Furnace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.LoomInventory;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecutterInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class MaterialsTest {
    private static final NamespacedKey ID_KEY = UtilitiesItems.ID_KEY;

    private static YamlConfiguration resource(String path) throws Exception {
        try (var in = MaterialsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static MaterialsConfig bundled() throws Exception {
        MaterialsConfig c = MaterialsConfig.load(resource("/materials.yml"), m -> true, id -> false);
        assertEquals(List.of(), c.problems());
        return c;
    }

    /**
     * Un ítem de verdad en lo que importa: material, cantidad y el id del PDC (null = vanilla, sin PDC). También lo
     * usa UtilitiesPluginTest, igual que {@link #compression} y {@link #materialChoices}.
     */
    public static ItemStack fake(Material type, String id, int amount) {
        ItemStack s = mock(ItemStack.class);
        when(s.getType()).thenReturn(type);
        when(s.getAmount()).thenReturn(amount);
        when(s.clone()).thenReturn(s);
        if (id != null) {
            ItemMeta meta = mock(ItemMeta.class);
            PersistentDataContainer pdc = mock(PersistentDataContainer.class);
            when(s.hasItemMeta()).thenReturn(true);
            when(s.getItemMeta()).thenReturn(meta);
            when(meta.getPersistentDataContainer()).thenReturn(pdc);
            when(s.getPersistentDataContainer()).thenReturn(pdc);
            when(pdc.has(ID_KEY, PersistentDataType.STRING)).thenReturn(true);
            when(pdc.get(ID_KEY, PersistentDataType.STRING)).thenReturn(id);
        }
        return s;
    }

    private static ItemStack stack(String id) {
        return fake(Material.STONE, id, 1);
    }

    private static String idOf(ItemStack s) {
        return s.hasItemMeta() ? s.getItemMeta().getPersistentDataContainer().get(ID_KEY, PersistentDataType.STRING) : null;
    }

    private static String x(Material base, int n) {
        return MaterialItems.compressedId(base, n);
    }

    /** La compresión del materials.yml del jar, sin registrar, con ítems que guardan cantidad e id. */
    public static CompressionRecipes compression() throws Exception {
        List<Material> bases = bundled().bases();
        MaterialItems items = mock(MaterialItems.class);
        when(items.create(anyString(), anyInt())).thenAnswer(inv -> {
            String id = inv.getArgument(0);
            Material base = bases.stream().filter(b -> id.startsWith(x(b, 0).replace("_x0", "_x"))).findFirst().orElseThrow();
            return fake(base, id, inv.getArgument(1));
        });
        return new CompressionRecipes(items, bases, (m, n) -> fake(m, null, n));
    }

    /** Las recetas registradas en un servidor simulado. */
    private static final class Fixture {
        final Server server = mock(Server.class);
        final List<Material> bases;
        final CompressionRecipes recipes;
        final List<Recipe> added;

        Fixture() throws Exception {
            bases = bundled().bases();
            recipes = compression();
            try (var choices = materialChoices()) {
                recipes.register(server);
            }
            ArgumentCaptor<Recipe> c = ArgumentCaptor.forClass(Recipe.class);
            verify(server, atLeast(0)).addRecipe(c.capture());
            added = c.getAllValues();
        }

        Recipe recipe(NamespacedKey key) {
            return added.stream().filter(r -> ((Keyed) r).getKey().equals(key)).findFirst().orElseThrow();
        }

        /** Lo que deja el servidor en la casilla de resultado tras nuestro PrepareItemCraftEvent. */
        Optional<ItemStack> craft(Recipe r, ItemStack... matrix) {
            PrepareItemCraftEvent e = mock(PrepareItemCraftEvent.class);
            CraftingInventory inv = mock(CraftingInventory.class);
            when(e.getRecipe()).thenReturn(r);
            when(e.getInventory()).thenReturn(inv);
            when(inv.getMatrix()).thenReturn(matrix);
            recipes.onCraft(e);
            ArgumentCaptor<ItemStack> c = ArgumentCaptor.forClass(ItemStack.class);
            verify(inv).setResult(c.capture());
            return Optional.ofNullable(c.getValue());
        }

        Optional<ItemStack> compress(Material base, ItemStack... matrix) {
            return craft(recipe(CompressionRecipes.compressKey(base)), matrix);
        }

        Optional<ItemStack> decompress(Material base, ItemStack... matrix) {
            return craft(recipe(CompressionRecipes.decompressKey(base)), matrix);
        }
    }

    /** Sin servidor, MaterialChoice no puede preguntar si el material es aire o un ítem (va a los registros). */
    public static MockedConstruction<RecipeChoice.MaterialChoice> materialChoices() {
        return mockConstruction(RecipeChoice.MaterialChoice.class, (c, ctx) -> {
            Object arg = ctx.arguments().get(0);
            Material m = arg instanceof Material mat ? mat : (Material) ((List<?>) arg).get(0);
            when(c.getChoices()).thenReturn(List.of(m));
            when(c.validate(false)).thenReturn(c);
            when(c.clone()).thenReturn(c);
        });
    }

    private static ItemStack[] nine(Material type, String id, int amount) {
        ItemStack[] m = new ItemStack[9];
        for (int i = 0; i < 9; i++) m[i] = fake(type, id, amount);
        return m;
    }

    @Test void compressionRoundTripIsExact() throws Exception {
        Fixture f = new Fixture();
        long start = 9L * 9 * 9 * 9 * 9;
        for (Material base : f.bases) {
            ShapedRecipe shaped = (ShapedRecipe) f.recipe(CompressionRecipes.compressKey(base));
            ShapelessRecipe shapeless = (ShapelessRecipe) f.recipe(CompressionRecipes.decompressKey(base));
            assertEquals(List.of(CompressionRecipes.SHAPE), List.of(shaped.getShape()));
            assertEquals(List.of(base), ((RecipeChoice.MaterialChoice) shaped.getChoiceMap().get(CompressionRecipes.SYMBOL)).getChoices());
            assertEquals(1, shapeless.getChoiceList().size());
            int slots = (int) String.join("", shaped.getShape()).chars().filter(c -> c == CompressionRecipes.SYMBOL).count();

            // Subida: cada casilla con la pila que cabe; cada crafteo gasta 1 de cada una y da lo que diga el handler.
            long count = start;
            String cur = null;
            for (int n = 1; n <= CompressionRecipes.LEVELS; n++) {
                assertEquals(0, count % slots, x(base, n));
                long out = 0;
                while (count > 0) {
                    int per = (int) Math.min(64, count / slots);
                    ItemStack[] matrix = new ItemStack[slots];
                    for (int i = 0; i < slots; i++) matrix[i] = fake(base, cur, per);
                    ItemStack r = f.craft(shaped, matrix).orElseThrow();
                    assertEquals(x(base, n), idOf(r));
                    count -= (long) slots * per;
                    out += (long) per * r.getAmount();
                }
                count = out;
                cur = x(base, n);
            }
            assertEquals(1, count);
            // Bajada por la receta sin forma.
            for (int n = CompressionRecipes.LEVELS; n >= 1; n--) {
                long out = 0;
                String smaller = n == 1 ? null : x(base, n - 1);
                while (count > 0) {
                    int per = (int) Math.min(64, count);
                    ItemStack r = f.craft(shapeless, fake(base, cur, per)).orElseThrow();
                    assertEquals(smaller, idOf(r));
                    assertEquals(base, r.getType());
                    count -= per;
                    out += (long) per * r.getAmount();
                }
                count = out;
                cur = smaller;
            }
            assertEquals(start, count, base.name());
        }
    }

    @Test void aNameChangeKeepsTheRecipesWorking() throws Exception {
        Fixture f = new Fixture();
        ItemStack[] renamed = nine(Material.COBBLESTONE, x(Material.COBBLESTONE, 2), 1);
        for (ItemStack s : renamed) {
            ItemMeta meta = s.getItemMeta();
            when(meta.hasDisplayName()).thenReturn(true);
            when(meta.displayName()).thenReturn(Component.text("Adoquín comprimido ×2"));
            when(meta.displayName()).thenReturn(Component.text("Compressed Cobblestone ×2")); // otro idioma
        }
        assertEquals(x(Material.COBBLESTONE, 3), idOf(f.compress(Material.COBBLESTONE, renamed).orElseThrow()));
        ItemStack one = renamed[0];
        ItemStack r = f.decompress(Material.COBBLESTONE, null, one, null).orElseThrow();
        assertEquals(x(Material.COBBLESTONE, 1), idOf(r));
        assertEquals(9, r.getAmount());
        // Un bloque vanilla renombrado (PDC vacío) sigue siendo vanilla.
        ItemStack[] plainRenamed = nine(Material.SAND, null, 1);
        for (ItemStack s : plainRenamed) {
            ItemMeta meta = mock(ItemMeta.class);
            PersistentDataContainer pdc = mock(PersistentDataContainer.class);
            when(s.hasItemMeta()).thenReturn(true);
            when(s.getItemMeta()).thenReturn(meta);
            when(meta.getPersistentDataContainer()).thenReturn(pdc);
            when(s.getPersistentDataContainer()).thenReturn(pdc);
            when(pdc.isEmpty()).thenReturn(true);
        }
        assertEquals(x(Material.SAND, 1), idOf(f.compress(Material.SAND, plainRenamed).orElseThrow()));
    }

    @Test void plainBlocksNeverGiveAHigherLevel() throws Exception {
        Fixture f = new Fixture();
        assertEquals(x(Material.DIRT, 1), idOf(f.compress(Material.DIRT, nine(Material.DIRT, null, 64)).orElseThrow()));
        // Una sola tierra en la rejilla casa con la receta de descomprimir: sin resultado, no el marcador.
        assertEquals(Optional.empty(), f.decompress(Material.DIRT, fake(Material.DIRT, null, 1)));
    }

    @Test void mixedOrForeignGridsGiveNothing() throws Exception {
        Fixture f = new Fixture();
        Material c = Material.COBBLESTONE;
        ItemStack[] mixed = nine(c, x(c, 1), 1);
        mixed[4] = fake(c, null, 1);
        assertEquals(Optional.empty(), f.compress(c, mixed));
        ItemStack[] levels = nine(c, x(c, 1), 1);
        levels[8] = fake(c, x(c, 2), 1);
        assertEquals(Optional.empty(), f.compress(c, levels));
        assertEquals(Optional.empty(), f.compress(c, nine(c, x(c, 5), 1)), "x5 es el tope");
        assertEquals(Optional.empty(), f.compress(c, nine(c, "otro_plugin_item", 1)));
        assertEquals(Optional.empty(), f.compress(c, nine(c, x(Material.DIRT, 1), 1)), "id de otra base");
        ItemStack[] eight = nine(c, null, 1);
        eight[0] = null;
        assertEquals(Optional.empty(), f.compress(c, eight));
        assertEquals(Optional.empty(), f.decompress(c, fake(c, "otro_plugin_item", 1)));
    }

    private static CrafterCraftEvent crafter(Recipe recipe, ItemStack... contents) {
        CrafterCraftEvent e = mock(CrafterCraftEvent.class);
        doReturn(recipe).when(e).getRecipe();
        Block block = mock(Block.class);
        Crafter crafter = mock(Crafter.class);
        Inventory inv = mock(Inventory.class);
        when(e.getBlock()).thenReturn(block);
        when(block.getState(false)).thenReturn(crafter);
        when(crafter.getInventory()).thenReturn(inv);
        when(inv.getContents()).thenReturn(contents);
        return e;
    }

    @Test void theCrafterPathIsValidated() throws Exception {
        Fixture f = new Fixture();
        Material g = Material.GRAVEL;
        CrafterCraftEvent ok = crafter(f.recipe(CompressionRecipes.compressKey(g)), nine(g, x(g, 3), 2));
        f.recipes.onCrafter(ok);
        ArgumentCaptor<ItemStack> c = ArgumentCaptor.forClass(ItemStack.class);
        verify(ok).setResult(c.capture());
        assertEquals(x(g, 4), idOf(c.getValue()));
        verify(ok, never()).setCancelled(true);

        CrafterCraftEvent bad = crafter(f.recipe(CompressionRecipes.compressKey(g)), nine(g, x(g, 5), 1));
        f.recipes.onCrafter(bad);
        verify(bad).setCancelled(true);
        verify(bad, never()).setResult(any());
        CrafterCraftEvent down = crafter(f.recipe(CompressionRecipes.decompressKey(g)), fake(g, x(g, 1), 1));
        f.recipes.onCrafter(down);
        verify(down).setResult(argThat(s -> s.getAmount() == 9 && idOf(s) == null && s.getType() == g));
    }

    @Test void recipesAreRemovedOnDisable() throws Exception {
        Fixture f = new Fixture();
        verify(f.server, times(12)).addRecipe(any(Recipe.class));
        List<NamespacedKey> keys = f.added.stream().map(r -> ((Keyed) r).getKey()).toList();
        assertEquals(12, Set.copyOf(keys).size());
        assertTrue(keys.stream().allMatch(k -> k.getNamespace().equals("rpgroll-utilities")));
        assertTrue(keys.contains(new NamespacedKey("rpgroll-utilities", "compress_cobblestone")));
        assertTrue(keys.contains(new NamespacedKey("rpgroll-utilities", "decompress_cobbled_deepslate")));

        f.recipes.unregister(f.server);
        keys.forEach(k -> verify(f.server).removeRecipe(k));
        f.recipes.unregister(f.server); // dos veces no quita nada más
        keys.forEach(k -> verify(f.server, times(1)).removeRecipe(k));
    }

    @Test void reRegisteringRemovesTheOldRecipesFirst() throws Exception {
        Fixture f = new Fixture();
        try (var choices = materialChoices()) {
            f.recipes.register(f.server);
        }
        verify(f.server, times(12)).removeRecipe(any(NamespacedKey.class));
        verify(f.server, times(24)).addRecipe(any(Recipe.class));
    }

    // --- Fase 3: claves, lista de pasos y guardia ---

    @Test void vanillaKeysUseThePluginNamespace() {
        assertEquals("rpgroll-utilities", UtilRecipe.KEY_NAMESPACE);
        assertEquals(UtilRecipe.KEY_NAMESPACE, CompressionRecipes.compressKey(Material.DIRT).getNamespace());
        assertEquals(UtilRecipe.KEY_NAMESPACE, CompressionRecipes.decompressKey(Material.DIRT).getNamespace());
        assertEquals(UtilRecipe.KEY_NAMESPACE, FirstTableRecipe.KEY.getNamespace());
        // El id del PDC y el modelo siguen en el namespace de los ítems.
        assertEquals("rpgroll_utilities", ID_KEY.getNamespace());
        assertEquals("rpgroll_utilities", MaterialItems.NAMESPACE);
    }

    private static UtilRecipe.Part part(String key, int amount) {
        return new UtilRecipe.Part(key, amount);
    }

    @Test void compressionRecipesListRealSteps() throws Exception {
        Fixture f = new Fixture();
        List<UtilRecipe> all = f.recipes.recipes();
        assertEquals(60, all.size());
        assertEquals(60, all.stream().map(UtilRecipe::id).distinct().count());
        assertEquals(all, f.recipes.recipes(), "orden determinista");
        assertTrue(all.stream().allMatch(r -> r.station().equals(UtilRecipe.CRAFTING) && r.tier() == 0 && r.energy() == 0));
        UtilRecipe up = all.stream().filter(r -> r.id().equals("compress_dirt/x3")).findFirst().orElseThrow();
        assertEquals(3, up.width());
        assertEquals(java.util.Collections.nCopies(9, part("compressed_dirt_x2", 1)), up.inputs());
        assertEquals(part("compressed_dirt_x3", 1), up.output());
        UtilRecipe first = all.stream().filter(r -> r.id().equals("compress_dirt")).findFirst().orElseThrow();
        assertEquals(java.util.Collections.nCopies(9, part("DIRT", 1)), first.inputs());
        assertEquals(part("compressed_dirt_x1", 1), first.output());
        UtilRecipe down = all.stream().filter(r -> r.id().equals("decompress_dirt")).findFirst().orElseThrow();
        assertEquals(0, down.width());
        assertEquals(List.of(part("compressed_dirt_x1", 1)), down.inputs());
        assertEquals(part("DIRT", 9), down.output());
        UtilRecipe down2 = all.stream().filter(r -> r.id().equals("decompress_dirt/x2")).findFirst().orElseThrow();
        assertEquals(List.of(part("compressed_dirt_x2", 1)), down2.inputs());
        assertEquals(part("compressed_dirt_x1", 9), down2.output());
    }

    private static ShapedRecipe firstTable() {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(FirstTableRecipe.KEY);
        return r;
    }

    @Test void onlyCompressionAcceptsOurItems() throws Exception {
        Fixture f = new Fixture();
        var guard = guard(f.recipes::accepts);
        Material g = Material.GRAVEL;
        ItemStack[] grid = nine(g, x(g, 1), 1);
        Recipe compression = f.recipe(CompressionRecipes.compressKey(g));
        assertTrue(f.recipes.accepts(compression));
        assertFalse(f.recipes.accepts(firstTable()));

        CraftingInventory blocked = mock(CraftingInventory.class);
        guard.onCraft(craft(firstTable(), blocked, grid));
        verify(blocked).setResult(null);
        CraftingInventory allowed = mock(CraftingInventory.class);
        guard.onCraft(craft(compression, allowed, grid));
        verify(allowed, never()).setResult(null);

        CrafterCraftEvent auto = crafter(firstTable(), grid);
        guard.onCrafter(auto);
        verify(auto).setCancelled(true);
        CrafterCraftEvent own = crafter(compression, grid);
        guard.onCrafter(own);
        verify(own, never()).setCancelled(true);
    }

    private static PrepareItemCraftEvent permissionCraft(Recipe recipe, CraftingInventory inv, Boolean node) {
        PrepareItemCraftEvent e = craft(recipe, inv);
        InventoryView view = mock(InventoryView.class);
        HumanEntity human = mock(HumanEntity.class);
        when(e.getView()).thenReturn(view);
        when(view.getPlayer()).thenReturn(human);
        when(human.isPermissionSet("rpgutilities.recipe.compress_dirt")).thenReturn(node != null);
        when(human.hasPermission("rpgutilities.recipe.compress_dirt")).thenReturn(Boolean.TRUE.equals(node));
        return e;
    }

    private static ShapedRecipe keyed(String namespace, String path) {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(new NamespacedKey(namespace, path));
        return r;
    }

    @Test void deniedRecipePermissionClearsTheResult() throws Exception {
        var guard = guard(r -> true);
        ShapedRecipe ours = keyed("rpgroll-utilities", "compress_dirt/x3");
        CraftingInventory denied = mock(CraftingInventory.class);
        guard.onCraftPermission(permissionCraft(ours, denied, false));
        verify(denied).setResult(null);
        CraftingInventory unset = mock(CraftingInventory.class);
        guard.onCraftPermission(permissionCraft(ours, unset, null));
        verify(unset, never()).setResult(null);
        CraftingInventory granted = mock(CraftingInventory.class);
        guard.onCraftPermission(permissionCraft(ours, granted, true));
        verify(granted, never()).setResult(null);
        CraftingInventory foreign = mock(CraftingInventory.class);
        guard.onCraftPermission(permissionCraft(keyed("minecraft", "compress_dirt"), foreign, false));
        verify(foreign, never()).setResult(null);
    }

    private static EventPriority craftPriority(Class<?> listener, String method) throws Exception {
        return listener.getMethod(method, PrepareItemCraftEvent.class).getAnnotation(EventHandler.class).priority();
    }

    /** Al revés, la compresión volvería a poner el resultado que el permiso acaba de quitar. */
    @Test void thePermissionIsCheckedAfterCompressionSetsItsResult() throws Exception {
        assertEquals(EventPriority.HIGHEST, craftPriority(VanillaGuardListener.class, "onCraftPermission"));
        assertEquals(EventPriority.HIGH, craftPriority(CompressionRecipes.class, "onCraft"));
    }

    // --- Estaciones vanilla ---

    private static VanillaGuardListener guard() throws Exception {
        return guard(r -> r instanceof Keyed k && k.getKey().getNamespace().equals("rpgroll_utilities"));
    }

    private static VanillaGuardListener guard(Predicate<Recipe> acceptsOurs) throws Exception {
        return new VanillaGuardListener(new MaterialItems(null, bundled()), acceptsOurs);
    }

    private static ShapedRecipe recipe(String namespace) {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(new NamespacedKey(namespace, "x"));
        return r;
    }

    private static PrepareItemCraftEvent craft(Recipe recipe, CraftingInventory inv, ItemStack... matrix) {
        PrepareItemCraftEvent e = mock(PrepareItemCraftEvent.class);
        when(e.getRecipe()).thenReturn(recipe);
        when(e.getInventory()).thenReturn(inv);
        when(inv.getMatrix()).thenReturn(matrix);
        return e;
    }

    @Test void craftingTableRejectsUtilitiesItemsInForeignRecipes() throws Exception {
        var guard = guard();
        ItemStack ours = stack("dust_iron");
        ItemStack plain = stack(null);
        CraftingInventory table = mock(CraftingInventory.class);
        guard.onCraft(craft(recipe("minecraft"), table, ours, null, plain));
        verify(table).setResult(null);
        CraftingInventory other = mock(CraftingInventory.class);
        guard.onCraft(craft(recipe("rpgroll"), other, ours));
        verify(other).setResult(null);
        CraftingInventory own = mock(CraftingInventory.class);
        guard.onCraft(craft(recipe("rpgroll_utilities"), own, ours));
        verify(own, never()).setResult(null);
        CraftingInventory vanilla = mock(CraftingInventory.class);
        guard.onCraft(craft(recipe("minecraft"), vanilla, plain, null));
        verify(vanilla, never()).setResult(null);
    }

    @Test void resultStationsRejectUtilitiesItems() throws Exception {
        var guard = guard();
        ItemStack[] withOurs = {stack("dust_iron"), null, null};
        ItemStack[] plain = {stack(null), stack(null), null};
        PrepareAnvilEvent anvil = mock(PrepareAnvilEvent.class);
        AnvilInventory anvilInv = mock(AnvilInventory.class);
        when(anvil.getInventory()).thenReturn(anvilInv);
        when(anvilInv.getContents()).thenReturn(withOurs);
        guard.onPrepareResult(anvil);
        verify(anvil).setResult(null);
        PrepareResultEvent cartography = mock(PrepareResultEvent.class);
        CartographyInventory cartInv = mock(CartographyInventory.class);
        when(cartography.getInventory()).thenReturn(cartInv);
        when(cartInv.getContents()).thenReturn(plain);
        guard.onPrepareResult(cartography);
        verify(cartography, never()).setResult(null);
    }

    private static InventoryClickEvent click(Inventory inv, InventoryType.SlotType slot, ItemStack... contents) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClickedInventory()).thenReturn(inv);
        when(e.getSlotType()).thenReturn(slot);
        when(inv.getContents()).thenReturn(contents);
        return e;
    }

    @Test void stonecutterLoomAndCartographyResultClicksAreBlocked() throws Exception {
        var guard = guard();
        for (Inventory inv : List.of(mock(StonecutterInventory.class), mock(LoomInventory.class),
                mock(CartographyInventory.class))) {
            InventoryClickEvent take = click(inv, InventoryType.SlotType.RESULT, stack("compressed_cobblestone_x1"), stack(null));
            guard.onResultClick(take);
            verify(take).setCancelled(true);
        }
        InventoryClickEvent plain = click(mock(StonecutterInventory.class), InventoryType.SlotType.RESULT, stack(null), stack(null));
        guard.onResultClick(plain);
        verify(plain, never()).setCancelled(true);
        InventoryClickEvent input = click(mock(LoomInventory.class), InventoryType.SlotType.CRAFTING, stack("dust_iron"));
        guard.onResultClick(input);
        verify(input, never()).setCancelled(true);
        InventoryClickEvent anvil = click(mock(AnvilInventory.class), InventoryType.SlotType.RESULT, stack("dust_iron"));
        guard.onResultClick(anvil); // el yunque ya lo cubre PrepareResultEvent
        verify(anvil, never()).setCancelled(true);
    }

    @Test void furnaceRejectsUtilitiesFuelAndInput() throws Exception {
        var guard = guard();
        ItemStack ours = stack("dust_coal");
        FurnaceBurnEvent burn = mock(FurnaceBurnEvent.class);
        when(burn.getFuel()).thenReturn(ours);
        guard.onBurn(burn);
        verify(burn).setCancelled(true);
        ItemStack coal = stack(null);
        FurnaceBurnEvent burnInput = mock(FurnaceBurnEvent.class);
        when(burnInput.getFuel()).thenReturn(coal);
        Block furnaceBlock = mock(Block.class);
        Furnace furnace = mock(Furnace.class);
        FurnaceInventory furnaceInv = mock(FurnaceInventory.class);
        when(burnInput.getBlock()).thenReturn(furnaceBlock);
        when(furnaceBlock.getState(false)).thenReturn(furnace);
        when(furnace.getInventory()).thenReturn(furnaceInv);
        when(furnaceInv.getSmelting()).thenReturn(ours);
        guard.onBurn(burnInput);
        verify(burnInput).setCancelled(true);
        BlockCookEvent cook = mock(BlockCookEvent.class);
        FurnaceRecipe smelt = mock(FurnaceRecipe.class);
        when(smelt.getKey()).thenReturn(NamespacedKey.minecraft("stone"));
        doReturn(smelt).when(cook).getRecipe();
        when(cook.getSource()).thenReturn(ours);
        guard.onCook(cook);
        verify(cook).setCancelled(true);
    }

    @Test void villagersDoNotTakeUtilitiesItems() throws Exception {
        var guard = guard();
        PlayerTradeEvent trade = mock(PlayerTradeEvent.class);
        Player p = mock(Player.class);
        InventoryView view = mock(InventoryView.class);
        MerchantInventory merchant = mock(MerchantInventory.class);
        when(trade.getPlayer()).thenReturn(p);
        when(p.getOpenInventory()).thenReturn(view);
        when(view.getTopInventory()).thenReturn(merchant);
        ItemStack emerald = stack(null);
        ItemStack plate = stack("plate_metal");
        when(merchant.getItem(0)).thenReturn(emerald);
        when(merchant.getItem(1)).thenReturn(plate);
        guard.onTrade(trade);
        verify(trade).setCancelled(true);
    }

    @Test void brewingStandRejectsUtilitiesItems() throws Exception {
        var guard = guard();
        BrewEvent brew = mock(BrewEvent.class);
        BrewerInventory brewer = mock(BrewerInventory.class);
        when(brew.getContents()).thenReturn(brewer);
        ItemStack dust = stack("dust_gold");
        when(brewer.getIngredient()).thenReturn(dust);
        guard.onBrew(brew);
        verify(brew).setCancelled(true);
    }

    @Test void crafterRejectsUtilitiesItemsInForeignRecipes() throws Exception {
        var guard = guard();
        CrafterCraftEvent auto = crafter(recipe("minecraft"), null, stack("gear"));
        guard.onCrafter(auto);
        verify(auto).setCancelled(true);
        CrafterCraftEvent own = crafter(recipe("rpgroll_utilities"), stack("gear"));
        guard.onCrafter(own);
        verify(own, never()).setCancelled(true);
    }

    private static BlockPlaceEvent place(ItemStack hand) {
        BlockPlaceEvent e = mock(BlockPlaceEvent.class);
        when(e.getItemInHand()).thenReturn(hand);
        return e;
    }

    @Test void compressedItemsCannotBePlaced() throws Exception {
        var guard = guard();
        BlockPlaceEvent compressed = place(stack("compressed_cobblestone_x1"));
        guard.onPlace(compressed);
        verify(compressed).setCancelled(true);
        BlockPlaceEvent top = place(stack("compressed_cobbled_deepslate_x5"));
        guard.onPlace(top);
        verify(top).setCancelled(true);
        // Un dispositivo (mismo PDC) y un bloque vanilla se colocan.
        BlockPlaceEvent device = place(stack("coal_generator"));
        guard.onPlace(device);
        verify(device, never()).setCancelled(true);
        BlockPlaceEvent vanilla = place(stack(null));
        guard.onPlace(vanilla);
        verify(vanilla, never()).setCancelled(true);
    }

    // --- Configuración e idiomas ---

    @Test void allMaterialsHaveNamesInAllLanguages() throws Exception {
        MaterialsConfig c = bundled();
        assertEquals(List.of("dust_iron", "dust_gold", "dust_copper", "dust_coal", "dust_diamond", "dust_obsidian",
                "plate_metal", "gear", "screw", "rod", "wire", "coil", "circuit_basic", "casing_basic",
                "ingot_steel", "ingot_bronze", "alloy_conductive", "alloy_reinforced", "plate_industrial",
                "circuit_advanced", "motor", "piston_industrial", "cell_component", "electronic_component",
                "casing_industrial", "processor", "processor_advanced", "casing_advanced", "crystal_energy",
                "alloy_ender", "upgrade_speed", "upgrade_efficiency", "upgrade_parallel", "filter_advanced", "silicon", "wafer_silicon",
                "graphite", "dust_enriched_iron", "dust_enriched_gold", "dust_enriched_copper", "scrap", "material_dense",
                "circuit_quantum", "core_advanced", "processor_quantum", "component_dimensional", "crystal_stabilized",
                "material_transcendent"), List.copyOf(c.tiers().keySet()));
        assertEquals(List.of(2, 2, 3), List.of(c.tiers().get("upgrade_speed"), c.tiers().get("upgrade_efficiency"),
                c.tiers().get("upgrade_parallel")));
        assertEquals(3, c.tiers().get("alloy_ender"));
        assertEquals(2, c.tiers().get("motor"));
        assertEquals(1, c.tiers().get("gear"));
        assertEquals(List.of(Material.COBBLESTONE, Material.DIRT, Material.GRAVEL, Material.SAND, Material.NETHERRACK,
                Material.COBBLED_DEEPSLATE), c.bases());
        MaterialItems items = new MaterialItems(null, c);
        List<String> ids = items.ids();
        assertEquals(78, ids.size());
        assertTrue(items.has("compressed_sand_x3"));
        assertFalse(items.has("coal_generator"));
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            YamlConfiguration y = resource("/lang/" + locale + ".yml");
            for (String id : ids) {
                String v = y.getString("material." + id + ".name");
                assertNotNull(v, locale + " " + id);
                assertFalse(v.isBlank(), locale + " " + id);
            }
        }
        assertEquals("Adoquín comprimido ×3", resource("/lang/es.yml").getString("material.compressed_cobblestone_x3.name"));
        assertEquals("Compressed Cobblestone ×3", resource("/lang/en.yml").getString("material.compressed_cobblestone_x3.name"));
        assertEquals("Pedregulho compactado ×3", resource("/lang/pt_BR.yml").getString("material.compressed_cobblestone_x3.name"));
    }

    /** Una por ranura: cada ranura de mejora de una máquina lleva una sola. */
    @Test void upgradesDoNotStack() throws Exception {
        LangManager lang = mock(LangManager.class);
        ItemMeta meta = mock(ItemMeta.class);
        when(meta.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        MaterialItems items = new MaterialItems(lang, bundled());
        try (var stacks = mockConstruction(ItemStack.class, (s, ctx) -> when(s.getItemMeta()).thenReturn(meta))) {
            items.create("gear", 1);
            verify(meta, never()).setMaxStackSize(any());
            for (String id : Upgrades.IDS) items.create(id, 1);
            verify(meta, times(3)).setMaxStackSize(1);
        }
    }

    @Test void invalidEntriesAreSkipped() {
        var y = YamlConfiguration.loadConfiguration(new StringReader("""
                materials:
                  gear: 1
                  Bad-Id: 1
                  motor: 7
                  wire: nope
                compression:
                  bases: [cobblestone, not_a_block, diamond_sword, sand]
                """));
        // sin servidor, isBlock no responde
        MaterialsConfig c = MaterialsConfig.load(y, m -> m != Material.DIAMOND_SWORD, id -> false);
        assertEquals(Map.of("gear", 1), c.tiers());
        assertEquals(List.of(Material.COBBLESTONE, Material.SAND), c.bases());
        assertEquals(Set.of("materials.Bad-Id", "materials.motor", "materials.wire", "compression.bases.not_a_block",
                "compression.bases.diamond_sword"), Set.copyOf(c.problems()));
    }

    @Test void materialIdsThatAreDeviceIdsAreSkipped() {
        var y = YamlConfiguration.loadConfiguration(new StringReader("""
                materials:
                  gear: 1
                  coal_generator: 1
                compression:
                  bases: [cobblestone, sand]
                """));
        Set<String> devices = Set.of("coal_generator", "compressed_sand_x4");
        MaterialsConfig c = MaterialsConfig.load(y, m -> true, devices::contains);
        assertEquals(Map.of("gear", 1), c.tiers());
        assertEquals(List.of(Material.COBBLESTONE), c.bases());
        assertEquals(Set.of("materials.coal_generator", "compression.bases.sand"), Set.copyOf(c.problems()));
    }

    @Test void tiersFourAndFiveAreValid() {
        var y = YamlConfiguration.loadConfiguration(new StringReader("materials:\n  a: 4\n  b: 5\n"));
        MaterialsConfig c = MaterialsConfig.load(y, m -> true, id -> false);
        assertEquals(Map.of("a", 4, "b", 5), c.tiers());
        assertEquals(List.of(), c.problems());
    }

    @Test void tiersZeroAndSixAreRejected() {
        var y = YamlConfiguration.loadConfiguration(new StringReader("materials:\n  a: 0\n  b: 6\n"));
        MaterialsConfig c = MaterialsConfig.load(y, m -> true, id -> false);
        assertEquals(Map.of(), c.tiers());
        assertEquals(Set.of("materials.a", "materials.b"), Set.copyOf(c.problems()));
    }

    /** Los 14 de la 4C-1, con su nivel; sus recetas llegan con las máquinas de la 4C-2. */
    @Test void newMaterialsOf4C1() throws Exception {
        MaterialsConfig c = bundled();
        assertEquals(List.of(), c.problems());
        Map<String, Integer> want = new java.util.LinkedHashMap<>();
        for (String id : List.of("silicon", "wafer_silicon", "graphite", "dust_enriched_iron", "dust_enriched_gold",
                "dust_enriched_copper")) want.put(id, 3);
        want.put("scrap", 2);
        for (String id : List.of("material_dense", "circuit_quantum", "core_advanced", "processor_quantum",
                "component_dimensional")) want.put(id, 4);
        want.put("crystal_stabilized", 5);
        want.put("material_transcendent", 5);
        want.forEach((id, tier) -> assertEquals(tier, c.tiers().get(id), id));
        assertEquals("Polvo de hierro enriquecido", resource("/lang/es.yml").getString("material.dust_enriched_iron.name"));
        assertEquals("Enriched Iron Dust", resource("/lang/en.yml").getString("material.dust_enriched_iron.name"));
        assertEquals("Pó de ferro enriquecido", resource("/lang/pt_BR.yml").getString("material.dust_enriched_iron.name"));
    }
}
