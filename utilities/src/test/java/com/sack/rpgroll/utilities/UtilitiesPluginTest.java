package com.sack.rpgroll.utilities;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.gui.RecipeViewerMenu;
import com.sack.rpgroll.utilities.gui.TableMenu;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialsTest;
import com.sack.rpgroll.utilities.recipe.FirstTableRecipe;
import com.sack.rpgroll.utilities.recipe.TableType;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Lo del plugin que no pide servidor; el orden de onDisable y la conexión con los eventos se miran en el banco. */
class UtilitiesPluginTest {
    /** En el orden en que se recorren al cerrar los menús. */
    private final List<Player> players = new ArrayList<>();
    private final Logger log = mock(Logger.class);
    /** Las recetas del servidor simulado. */
    private final Map<NamespacedKey, Recipe> recipes = new HashMap<>();
    private final Server server = mock(Server.class);

    @AfterEach void tearDown() {
        players.forEach(GUIListener::unregisterGUI);
    }

    private Player player() {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        players.add(p);
        return p;
    }

    /** Otro jugador, con una mesa de verdad como menú activo. */
    private Player withTable() {
        Player p = player();
        Device d = new Device(UUID.randomUUID(), TestBlocks.table(1), new BlockPos("w", 1, 2, 3),
                UUID.randomUUID(), "PUBLIC", DeviceState.OFF, new HashMap<>(), mock(DeviceInventory.class));
        try (var bukkit = mockStatic(Bukkit.class)) {
            GUIListener.registerGUI(p, new TableMenu(p, d, mock(LangManager.class), null, null, null, null, null, null,
                    null, null, ""));
        }
        return p;
    }

    /** Otro jugador, con el visor de recetas de verdad como menú activo. */
    private Player withViewer() {
        Player p = player();
        try (var bukkit = mockStatic(Bukkit.class)) {
            GUIListener.registerGUI(p, new RecipeViewerMenu(p, mock(LangManager.class), null, null, null, null, null, ""));
        }
        return p;
    }

    /** auto = los fondos del jar si su pack se registró en SackResourcePack; si no, cofres normales. */
    @Test void menusPackAutoUsesTheJarBackgroundsOnlyWithTheirPack() {
        assertEquals("rpgroll_utilities:menus", UtilitiesPlugin.menusPack("auto", true));
        assertEquals("rpgroll_utilities:menus", UtilitiesPlugin.menusPack(" AUTO ", true));
        assertEquals("", UtilitiesPlugin.menusPack("auto", false));
        assertEquals("", UtilitiesPlugin.menusPack("", true));
        assertEquals("", UtilitiesPlugin.menusPack(null, true));
        assertEquals("sackito:menus", UtilitiesPlugin.menusPack("sackito:menus", false));
    }

    @Test void closesOurMenusAndNoOthers() {
        Player none = player();
        Player foreign = player();
        GUIListener.registerGUI(foreign, mock(InventoryGUI.class));
        Player table = withTable();
        Player viewer = withViewer();

        UtilitiesPlugin.closeMenus(players, log);

        verify(table).closeInventory();
        verify(viewer).closeInventory();
        verify(foreign, never()).closeInventory();
        verify(none, never()).closeInventory();
    }

    @Test void aMenuThatFailsToCloseDoesNotLeaveTheNextOneOpen() {
        Player broken = withViewer();
        Player next = withTable();
        doThrow(new IllegalStateException("boom")).when(broken).closeInventory();

        assertDoesNotThrow(() -> UtilitiesPlugin.closeMenus(players, log));

        verify(broken).closeInventory();
        verify(next).closeInventory();
    }

    private void register(CompressionRecipes compression, Supplier<Optional<ItemStack>> table) {
        when(server.addRecipe(any(Recipe.class))).thenAnswer(i -> {
            Recipe r = i.getArgument(0);
            assertNull(recipes.putIfAbsent(((Keyed) r).getKey(), r), "el servidor no admite una clave repetida");
            return true;
        });
        when(server.removeRecipe(any(NamespacedKey.class)))
                .thenAnswer(i -> recipes.remove(i.<NamespacedKey>getArgument(0)) != null);
        try (var choices = MaterialsTest.materialChoices()) {
            UtilitiesPlugin.registerRecipes(server, compression, table);
        }
    }

    private static Optional<ItemStack> table() {
        return Optional.of(MaterialsTest.fake(Material.PAPER, TableType.id(1), 1));
    }

    /** Las 12 de compresión, que {@code accepts} reconoce, y la primera mesa, que no. */
    private void assertAllRegistered(CompressionRecipes compression) {
        assertEquals(13, recipes.size());
        assertEquals(List.of(FirstTableRecipe.KEY), recipes.values().stream().filter(r -> !compression.accepts(r))
                .map(r -> ((Keyed) r).getKey()).toList());
    }

    @Test void theRecipesComeBackAfterTheServerDropsThem() throws Exception {
        CompressionRecipes compression = MaterialsTest.compression();
        register(compression, UtilitiesPluginTest::table);
        assertAllRegistered(compression);
        recipes.clear(); // lo que hace /minecraft:reload
        register(compression, UtilitiesPluginTest::table);
        assertAllRegistered(compression);
    }

    @Test void registeringAgainReplacesTheRecipes() throws Exception {
        CompressionRecipes compression = MaterialsTest.compression();
        register(compression, UtilitiesPluginTest::table);
        register(compression, UtilitiesPluginTest::table);
        assertAllRegistered(compression);
    }

    @Test void theReloadEventDoesNothingIfThePluginDidNotFinishStarting() {
        // Sin constructor ni onEnable: sus campos son null, como en un arranque a medias
        UtilitiesPlugin plugin = mock(UtilitiesPlugin.class, CALLS_REAL_METHODS);
        assertDoesNotThrow(() -> plugin.onResourcesReloaded(mock(ServerResourcesReloadedEvent.class)));
    }

    @Test void theFirstTableItemIsRequestedOnEveryRegistration() throws Exception {
        CompressionRecipes compression = MaterialsTest.compression();
        List<ItemStack> created = new ArrayList<>();
        Supplier<Optional<ItemStack>> table = () -> {
            created.add(table().orElseThrow());
            return Optional.of(created.getLast());
        };
        for (int times = 1; times <= 2; times++) { // el segundo sería el del idioma nuevo
            register(compression, table);
            assertEquals(times, created.size());
            assertSame(created.getLast(), recipes.get(FirstTableRecipe.KEY).getResult());
        }
    }
}
