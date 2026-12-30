package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.FluidDef;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Lo que comparten las pruebas de los menús de una máquina. Un texto del idioma es aquí su clave y sus valores. */
abstract class MachineMenuFixture {
    final FakeStacks stacks = new FakeStacks();
    final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.ofNullable(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> false, m -> stacks.of(m.name(), 1), stacks);
    final MachineRecipes recipes = new MachineRecipes(List.of(
            new UtilRecipe("crusher/iron", "crusher", 2, 0, List.of(new Part("RAW_IRON", 1)), new Part("dust_iron", 2), 2000, 100),
            new UtilRecipe("extruder/cobble", "extruder", 2, 0, List.of(), new Part("COBBLESTONE", 1), 100, 20,
                    Map.of(), Map.of(), Map.of("water", 1000L), List.of()),
            new UtilRecipe("extruder/steam", "extruder", 2, 0, List.of(), Part.EMPTY, 100, 20,
                    Map.of("water", 10L), Map.of("steam", 10L), Map.of(), List.of())));
    final FluidsConfig fluids = new FluidsConfig(Map.of(
            "water", new FluidDef("water", Map.of("es", "Agua", "en", "Water"), 0x3F76E4, Material.WATER_BUCKET, Material.WATER),
            "lava", new FluidDef("lava", Map.of("es", "Lava"), 0xE85A12, Material.LAVA_BUCKET, Material.LAVA),
            "steam", new FluidDef("steam", Map.of("es", "Vapor"), 0xFFFFFF, null, null)), List.of());
    final Map<Inventory, ItemStack[]> contents = new HashMap<>();
    final Map<ItemStack, Material> buttons = new HashMap<>();
    final Map<ItemStack, String> names = new HashMap<>();
    final Map<ItemStack, List<String>> lores = new HashMap<>();
    final Player player = mock(Player.class);
    final ChunkIndex index = new ChunkIndex();
    final TrustRepository trust = mock(TrustRepository.class);
    final LangManager lang = mock(LangManager.class, inv -> switch (inv.getMethod().getName()) {
        case "raw" -> text(inv.getArguments());
        case "component" -> Component.text(text(inv.getArguments()));
        default -> null;
    });
    long ticks;
    final List<String> emptied = new java.util.ArrayList<>();
    final List<Device> learned = new java.util.ArrayList<>();
    final FluidIcons fluidIcons = new FluidIcons(lang, () -> fluids, () -> items, stacks, () -> "es",
            new Emptying(() -> ticks, (who, d, what) -> emptied.add(what)), (p, d) -> learned.add(d));
    /** Lo que se ve en el último menú abierto. */
    ItemStack[] top;
    Location location = new Location(null, 1.5, 2.5, 3.5); // el centro del bloque de la máquina
    boolean allowed = true;
    MachineMenu.Blueprint blueprint;
    Device device;
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ItemBuilder> fillers;
    private MockedConstruction<ItemBuilder> builders;

    static String text(Object[] args) {
        return Arrays.stream(args).map(a -> a instanceof ComponentLike c ? plain(c.asComponent()) : String.valueOf(a))
                .collect(Collectors.joining(" "));
    }

    static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    @BeforeEach void open() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), nullable(Component.class)))
                .thenAnswer(i -> inventory(i.getArgument(1)));
        OfflinePlayer owner = mock(OfflinePlayer.class);
        when(owner.getName()).thenReturn("Sack");
        bukkit.when(() -> Bukkit.getOfflinePlayer(any(UUID.class))).thenReturn(owner);
        fillers = mockStatic(ItemBuilder.class);
        builders = mockConstruction(ItemBuilder.class, withSettings().defaultAnswer(RETURNS_SELF), (b, ctx) -> {
            ItemStack built = mock(ItemStack.class);
            buttons.put(built, (Material) ctx.arguments().get(0));
            when(b.setName(any())).thenAnswer(i -> {
                names.put(built, plain(i.getArgument(0)));
                return b;
            });
            when(b.setLore(anyList())).thenAnswer(i -> {
                lores.put(built, i.<List<Component>>getArgument(0).stream().map(MachineMenuFixture::plain).toList());
                return b;
            });
            when(b.build()).thenReturn(built);
        });
        when(player.openInventory(any(Inventory.class))).thenAnswer(i -> {
            top = contents.get(i.<Inventory>getArgument(0));
            return null;
        });
        World world = mock(World.class);
        when(world.getName()).thenReturn("w");
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(i -> location);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        stacks.setup = (k, s) -> {
            when(s.isEmpty()).thenAnswer(i -> s.getAmount() <= 0);
            when(s.asQuantity(anyInt())).thenAnswer(i -> stacks.of(k, i.getArgument(0)));
            ItemMeta meta = mock(ItemMeta.class);
            doAnswer(i -> names.put(s, plain(i.getArgument(0)))).when(meta).displayName(any());
            doAnswer(i -> lores.put(s, i.<List<Component>>getArgument(0).stream().map(MachineMenuFixture::plain).toList()))
                    .when(meta).lore(anyList());
            when(s.getItemMeta()).thenReturn(meta);
            when(s.translationKey()).thenReturn("item." + k);
        };
        stacks.max = k -> k.startsWith("PAPER#upgrade_") ? 1 : 64;
        device = machine("crusher", 3, 1, player.getUniqueId());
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

    @AfterEach void close() {
        GUIListener.unregisterGUI(player);
        builders.close();
        fillers.close();
        bukkit.close();
    }

    Device machine(String id, int inputs, int x, UUID owner) {
        return machine(id, inputs, 6, x, owner);
    }

    Device machine(String id, int inputs, int outputs, int x, UUID owner) {
        MachineType type = new MachineType(new MachineSpec(id, 2, inputs, outputs, false), EnergyConfig.DEFAULTS, () -> recipes,
                () -> items, d -> { });
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 2, 3), owner, "PUBLIC", DeviceState.NO_INPUT,
                new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        index.put(d);
        return d;
    }

    /** Una máquina con sus cuatro depósitos: entrada, entrada (escondida si {@code in2} es 0), salida y salida escondida. */
    Device wetMachine(String id, long in1, long in2, long out) {
        MachineType type = new MachineType(new MachineSpec(id, 2, 1, 1, false, List.of(new TankSpec(FluidRole.INPUT, in1),
                new TankSpec(FluidRole.INPUT, in2), new TankSpec(FluidRole.OUTPUT, out), new TankSpec(FluidRole.OUTPUT, 0))),
                EnergyConfig.DEFAULTS, () -> recipes, () -> items, d -> { }, () -> BlockLook.of(id), () -> fluids,
                RandomGenerator::getDefault);
        return put(type);
    }

    /** Un dispositivo nuevo en el sitio de {@link #device}. */
    Device put(DeviceType type) {
        index.remove(device.id);
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 2, 3), player.getUniqueId(), "PUBLIC",
                DeviceState.NO_INPUT, new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        index.put(d);
        return device = d;
    }

    MachineMenu machineMenu() { return machineMenu(null); }

    MachineMenu machineMenu(com.sack.rpgroll.utilities.order.Orders orders) {
        MachineMenu m = new MachineMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed,
                id -> stacks.of("PAPER#" + id, 1), fluidIcons, blueprint, orders);
        m.open();
        return m;
    }

    InventoryClickEvent click(InventoryGUI menu, int slot, ClickType type, ItemStack cursor) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(type);
        when(e.getRawSlot()).thenReturn(slot);
        when(e.getCursor()).thenReturn(cursor);
        menu.handleClick(e);
        verify(e).setCancelled(true);
        return e;
    }

    InventoryClickEvent shiftFromPlayer(InventoryGUI menu, ItemStack stack) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        when(e.getCurrentItem()).thenReturn(stack);
        menu.handlePlayerInventoryClick(e);
        return e;
    }

    /** Un clic en el inventario del jugador; {@link com.sack.rpgroll.gui.listener.GUIListener} ya lo ha cancelado. */
    InventoryClickEvent own(InventoryGUI menu, ClickType type, InventoryAction action) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(type);
        when(e.getAction()).thenReturn(action);
        menu.handlePlayerInventoryClick(e);
        return e;
    }

    /** El cubo tiene que poder llegar al cursor: un clic sencillo en lo suyo es el del juego, y nada más. */
    void ownInventoryKeepsSimpleClicks(InventoryGUI menu) {
        verify(own(menu, ClickType.LEFT, InventoryAction.PICKUP_ALL)).setCancelled(false);
        verify(own(menu, ClickType.RIGHT, InventoryAction.PLACE_ONE)).setCancelled(false);
        verify(own(menu, ClickType.DOUBLE_CLICK, InventoryAction.COLLECT_TO_CURSOR), never()).setCancelled(false);
        verify(own(menu, ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP), never()).setCancelled(false);
        verify(own(menu, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY), never()).setCancelled(false);
    }

    /** Lo que hay en una ranura de la máquina, por ejemplo «RAW_IRON x5»; vacío si no hay nada. */
    String in(int slot) {
        ItemStack s = device.inventory.get(slot);
        return s.getAmount() == 0 ? "" : stacks.kind(s) + " x" + s.getAmount();
    }

    void fill(int slot, String kind, int amount) {
        device.inventory.insertAll(List.of(stacks.of(kind, amount)), slot, slot + 1, false);
        device.dirty = false;
    }

    static final String SPEED = "PAPER#" + Upgrades.SPEED;
}
