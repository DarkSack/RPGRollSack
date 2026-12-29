package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.TrustRepository;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class MenuIdsTest {
    private static final List<String> IDS = List.of(MainMenu.ID, DeviceMenu.ID, AccessMenu.ID,
            AdminDevicesMenu.ID, ConfirmMenu.ID, TableMenu.ID, RecipeViewerMenu.ID, FacesMenu.ID, PatternMenu.ID,
            SorterMenu.ID, FilterMenu.ID);

    @Test void everyMenuIdHasALangTitleInAllThreeLocales() throws Exception {
        for (String locale : List.of("es", "en", "pt_BR")) {
            var yml = YamlConfiguration.loadConfiguration(new InputStreamReader(
                    getClass().getResourceAsStream("/lang/" + locale + ".yml"), StandardCharsets.UTF_8));
            for (String id : IDS) {
                // El del dispositivo es header: un lang/ ya instalado conserva el «Dispositivo: {type}» que no cabe.
                String key = "menu." + id + (id.equals("device") ? ".header" : ".title");
                assertNotNull(yml.getString(key), locale + " sin " + key);
            }
        }
    }

    /** YAML lee on, off, yes y no sin comillas como verdadero o falso: el texto saldría vacío. */
    @Test void noTextIsKeyedByABoolean() throws Exception {
        for (String locale : List.of("es", "en", "pt_BR")) {
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("src/main/resources/lang/" + locale + ".yml"))) {
                assertTrue(!line.strip().toLowerCase().matches("(on|off|yes|no|true|false):.*"), locale + ": " + line);
            }
        }
    }

    @Test void menuIdsAreValidFontPaths() {
        assertEquals5(IDS);
        IDS.forEach(id -> assertTrue(id.matches("[a-z0-9_/]+"), id));
    }

    /** Cada fondo que piden los menús está dibujado en el pack del jar (DeviceMenu, uno por número de filas). */
    @Test void everyBackgroundIsDrawnInTheJarPack() {
        List<String> backgrounds = new java.util.ArrayList<>(IDS.stream().filter(id -> !id.equals(DeviceMenu.ID)).toList());
        for (int rows = 1; rows <= 6; rows++) {
            backgrounds.add(DeviceMenu.background(rows * 9));
        }
        // Los de los fluidos: el del generador de combustión y los respaldos de los bloques sin fondo propio.
        backgrounds.addAll(List.of("fluid_device", "tank_generic", "pump_generic", "machine_generic_fluid", "detector"));
        assertEquals("device_3", DeviceMenu.background(27));
        assertEquals(28, MainMenu.GRID.length);
        assertEquals(List.of(10, 16, 19, 43), List.of(MainMenu.GRID[0], MainMenu.GRID[6], MainMenu.GRID[7], MainMenu.GRID[27]));
        for (String id : backgrounds) {
            String base = "/resourcepack/assets/rpgroll_utilities/";
            assertNotNull(getClass().getResource(base + "font/menus/" + id + ".json"), id + ": falta su fuente");
            assertNotNull(getClass().getResource(base + "textures/menus/" + id + ".png"), id + ": falta su dibujo");
        }
        assertNotNull(getClass().getResource("/resourcepack/assets/rpgroll_utilities/items/menus/invisible.json"));
    }

    /** El fondo de cada máquina lo trae su expansión. */
    @Test void eachMachineHasItsOwnBackground() {
        assertEquals("machine_crusher", com.sack.rpgroll.utilities.block.BlockLook.of("crusher").menu());
    }

    private static void assertEquals5(List<String> ids) {
        org.junit.jupiter.api.Assertions.assertEquals(List.of("main", "device", "access", "admin_devices", "confirm", "table", "recipes", "faces", "pattern", "sorter", "filter"), ids);
    }

    /** Un menú sobre un dispositivo de 27 ranuras; el inventario es un mock para ver qué se le llama. */
    private record Fixture(DeviceMenu menu, DeviceInventory inv, Player player, Device device, ChunkIndex index,
            AtomicBoolean allowed) {}

    private static Fixture fixture() {
        DeviceType type = mock(DeviceType.class);
        when(type.id()).thenReturn("furnace");
        when(type.inventorySize()).thenReturn(27);
        DeviceInventory inv = mock(DeviceInventory.class);
        when(inv.size()).thenReturn(27);
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 2, 3), UUID.randomUUID(), "PUBLIC",
                DeviceState.OFF, new HashMap<>(), inv);
        ChunkIndex index = new ChunkIndex();
        index.put(d);
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(d.owner);
        org.bukkit.World world = mock(org.bukkit.World.class);
        when(world.getName()).thenReturn("w");
        when(p.getWorld()).thenReturn(world);
        when(p.getLocation()).thenReturn(new org.bukkit.Location(world, 1.5, 2.5, 3.5));
        AtomicBoolean allowed = new AtomicBoolean(true);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), nullable(net.kyori.adventure.text.Component.class)))
                    .thenReturn(mock(Inventory.class));
            return new Fixture(new DeviceMenu(p, d, mock(LangManager.class), index, mock(TrustRepository.class),
                    Runnable::run, (pl, dev) -> allowed.get(), null), inv, p, d, index, allowed);
        }
    }

    @Test void deviceMenuRejectsHotbarSwapIntoDeviceSlots() {
        var f = fixture();
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.NUMBER_KEY);
        when(e.getAction()).thenReturn(InventoryAction.HOTBAR_SWAP);
        when(e.getRawSlot()).thenReturn(3);

        f.menu().handleClick(e);

        verify(e).setCancelled(true);
        verify(f.inv(), never()).insert(any(), anyBoolean());
        verify(f.inv(), never()).extract(anyInt(), anyInt(), anyBoolean());
    }

    /** Tras un /tp con el menú abierto no se puede sacar ni meter nada: se cierra con aviso. */
    @Test void deviceMenuClickFromOutOfReachClosesWithoutTouchingTheDevice() {
        var f = fixture();
        org.bukkit.Location far = new org.bukkit.Location(null, 1.5, 2.5, 12.0); // 8,5 bloques del centro
        when(f.player().getLocation()).thenReturn(far);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.LEFT);
        when(e.getRawSlot()).thenReturn(3);

        f.menu().handleClick(e);

        verify(e).setCancelled(true);
        verify(f.player()).closeInventory();
        verify(f.inv(), never()).insert(any(), anyBoolean());
        verify(f.inv(), never()).extract(anyInt(), anyInt(), anyBoolean());
    }

    @Test void deviceMenuShiftClickGoesThroughItemHandler() {
        var f = fixture();
        ItemStack stack = mock(ItemStack.class);
        when(stack.getAmount()).thenReturn(5);
        when(f.inv().insert(stack, false)).thenReturn(5);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.SHIFT_LEFT);
        when(e.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        when(e.getCurrentItem()).thenReturn(stack);

        f.menu().handlePlayerInventoryClick(e);

        verify(f.inv(), times(1)).insert(stack, false);
        verify(e).setCurrentItem(null);
        assertTrue(f.device().dirty);
    }

    @Test void deviceMenuKeepsSimpleClicksInThePlayersInventory() {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.LEFT);
        when(e.getAction()).thenReturn(InventoryAction.PICKUP_ALL);
        fixture().menu().handlePlayerInventoryClick(e);
        verify(e).setCancelled(false);
    }

    @Test void shiftWithdrawIntoPartialStackMovesExactAmount() {
        var f = fixture();
        ItemStack there = mock(ItemStack.class);
        when(there.getAmount()).thenReturn(64);
        when(f.inv().get(3)).thenReturn(there);
        // CraftBukkit muta el argumento de addItem al rellenar pilas parciales; aquí queda en 10.
        java.util.concurrent.atomic.AtomicInteger amount = new java.util.concurrent.atomic.AtomicInteger(64);
        ItemStack sim = mock(ItemStack.class);
        when(sim.getAmount()).thenAnswer(i -> amount.get());
        when(f.inv().extract(3, 64, true)).thenReturn(sim);
        var pi = mock(org.bukkit.inventory.PlayerInventory.class);
        when(pi.addItem(any(ItemStack.class))).thenAnswer(i -> {
            amount.set(10);
            return new HashMap<Integer, ItemStack>();
        });
        when(f.player().getInventory()).thenReturn(pi);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.SHIFT_LEFT);
        when(e.getRawSlot()).thenReturn(3);

        f.menu().handleClick(e);

        verify(f.inv()).extract(3, 64, false);
    }

    @Test void revokedAccessClosesTheMenuOnNextClick() {
        var f = fixture();
        f.allowed().set(false);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.LEFT);
        when(e.getRawSlot()).thenReturn(3);

        f.menu().handleClick(e);

        verify(f.player()).closeInventory();
        verify(f.inv(), never()).extract(anyInt(), anyInt(), anyBoolean());
    }

    @Test void adminActionOnReloadedDeviceDoesNothing() throws Exception {
        var f = fixture();
        Device old = f.device();
        // El chunk se recargó: el índice tiene otro objeto con el mismo id.
        Device reloaded = new Device(old.id, old.type, old.pos, old.owner, "PUBLIC", DeviceState.OFF, new HashMap<>(),
                old.inventory);
        f.index().put(reloaded);
        var audit = mock(com.sack.rpgroll.utilities.audit.AuditLog.class);
        var devices = mock(com.sack.rpgroll.utilities.device.DeviceService.class);
        when(f.player().hasPermission("rpgutilities.admin")).thenReturn(true);
        AdminDevicesMenu menu;
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), nullable(net.kyori.adventure.text.Component.class)))
                    .thenReturn(mock(Inventory.class));
            menu = new AdminDevicesMenu(f.player(), mock(LangManager.class), f.index(),
                    mock(com.sack.rpgroll.gui.ChatPromptManager.class), audit, devices, Runnable::run, () -> { });
        }
        var shown = AdminDevicesMenu.class.getDeclaredField("shown");
        shown.setAccessible(true);
        shown.set(menu, List.of(old));
        for (ClickType t : List.of(ClickType.RIGHT, ClickType.LEFT, ClickType.SHIFT_LEFT)) {
            InventoryClickEvent e = mock(InventoryClickEvent.class);
            when(e.getClick()).thenReturn(t);
            when(e.getRawSlot()).thenReturn(0);
            menu.handleClick(e);
        }

        verifyNoInteractions(audit, devices);
    }

    @Test void finalReviewTextsExistInAllThreeLocales() throws Exception {
        for (String locale : List.of("es", "en", "pt_BR")) {
            var yml = YamlConfiguration.loadConfiguration(new InputStreamReader(
                    getClass().getResourceAsStream("/lang/" + locale + ".yml"), StandardCharsets.UTF_8));
            for (String key : List.of("place.failed", "command.description", "menu.admin_devices.resumed",
                    "rpgu.restore.unsupported", "rpgu.inspect.busy_yes", "rpgu.inspect.busy_no", "rpgu.modules.info",
                    "device.debug_buffer.name")) {
                assertNotNull(yml.getString(key), locale + " sin " + key);
            }
        }
    }

    @Test void energyLineAppearsOnlyForEnergyDevices() {
        var lang = mock(LangManager.class);
        var line = mock(net.kyori.adventure.text.Component.class);
        var bar = mock(net.kyori.adventure.text.Component.class);
        when(lang.raw("menu.device.energy_full")).thenReturn("#");
        when(lang.raw("menu.device.energy_empty")).thenReturn("-");
        when(lang.component("menu.device.energy", "stored", "2,500", "capacity", "10,000")).thenReturn(line);
        when(lang.component("menu.device.energy_bar", "bar", "##--------")).thenReturn(bar);
        DeviceType plain = mock(DeviceType.class);
        DeviceType battery = mock(DeviceType.class);
        when(battery.energy()).thenReturn(new com.sack.rpgroll.utilities.api.EnergySpec(10_000, 100, 100,
                com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0));
        HashMap<String, String> data = new HashMap<>();
        data.put("energy", "2500");
        Device withEnergy = new Device(UUID.randomUUID(), battery, new BlockPos("w", 1, 2, 3), UUID.randomUUID(),
                "PUBLIC", DeviceState.OFF, data, mock(DeviceInventory.class));
        Device without = new Device(UUID.randomUUID(), plain, new BlockPos("w", 1, 2, 3), UUID.randomUUID(),
                "PUBLIC", DeviceState.OFF, new HashMap<>(), mock(DeviceInventory.class));

        org.junit.jupiter.api.Assertions.assertEquals(List.of(line, bar), DeviceMenu.energyLines(lang, withEnergy));
        assertTrue(DeviceMenu.energyLines(lang, without).isEmpty());
    }
}
