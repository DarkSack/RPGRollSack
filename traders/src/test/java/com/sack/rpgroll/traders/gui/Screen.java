package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.item.ItemMatcher;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.registry.OwnItemSettings;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import com.sack.rpgroll.traders.stall.StallService;
import java.util.HashMap;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.PlayerInventory;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.contract.ContractService.Notice;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.FakeQuests;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.ContentEditor;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Un jugador mirando los menús de los contratos, sin servidor: qué hay en cada casilla y qué pasa al pulsarla. */
final class Screen {

    static final UUID ANA = new UUID(0, 1);

    final Shop shop = new Shop();
    final FakeCurrency money = new FakeCurrency();
    final FakeInventory inventory = new FakeInventory();
    final FakeQuests quests = new FakeQuests();
    final List<Notice> notices = new ArrayList<>();
    final Player player = mock(Player.class);
    /** Cada mensaje es su clave con sus datos: «reputation.points [points, 3]». */
    final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() != Component.class ? null
            : Component.text(Arrays.stream(i.getRawArguments()).map(a -> a instanceof Object[] o
            ? Arrays.toString(Arrays.stream(o).map(Screen::plain).toArray()) : String.valueOf(a))
            .reduce((a, b) -> a + " " + b).orElse("")));
    ContractSettings settings;
    OwnItemSettings own = Settings.items("");
    /** El inventario del jugador, para los menús que lo miran. */
    final ItemStack[] bag = new ItemStack[36];
    final TraderSpawnService spawns = mock(TraderSpawnService.class);
    final StallService stalls = mock(StallService.class);
    final ContractService contracts;
    final TradersServices services;
    /** Casilla → material, nombre y líneas de lo que hay en el último menú abierto. */
    Map<Integer, String> shown = new TreeMap<>();

    /** Lo que espera a que el jugador escriba: la pregunta y qué hacer con la respuesta. */
    private String question;
    private Consumer<String> waiting;

    Screen(String contractsYaml) {
        this(contractsYaml, null);
    }

    /** @param data carpeta donde copiar comerciantes e intercambios para que el editor los cambie; null = sin editor */
    Screen(String contractsYaml, Path data) {
        settings = Settings.contracts(contractsYaml);
        contracts = new ContractService(shop.store, shop.clock, ZoneOffset.UTC, () -> settings, shop.reputation,
                (id, permission) -> shop.permissions.contains(permission), shop.transactions(money, 0).exchange(),
                FakeItems.factory(), () -> money, id -> inventory, notices::add);
        contracts.link(quests);
        TradeTransactionService transactions = shop.transactions(money, 0);
        services = new TradersServices(shop.registry, shop.engine(money), shop.schedule, shop.pricing, shop.demand, shop.stock, shop.quotes,
                transactions, transactions.mailbox(), new ItemMatcher(FakeItems.factory()), FakeItems.factory(), FakeItems.codec(), lang, shop.store, () -> money,
                spawns, null, shop.reputation, contracts, new OwnItems(() -> own, lang, id -> false, Stacks::blank), stalls, editor(data), prompts(),
                Runnable::run);
        when(player.getUniqueId()).thenReturn(ANA);
        Location here = mock(Location.class);
        when(player.getLocation()).thenReturn(here);
        when(player.isConnected()).thenReturn(true);
        PlayerInventory carried = carried();
        when(player.getInventory()).thenReturn(carried);
        TradersMenus.register("", false);
    }

    private ContentEditor editor(Path data) {
        if (data == null) {
            return null;
        }
        shop.copyTo(data);
        shop.load(data);
        return new ContentEditor(data, () -> shop.load(data));
    }

    private ChatPromptManager prompts() {
        return mock(ChatPromptManager.class, i -> {
            if (i.getMethod().getName().equals("promptKey")) {
                question = i.getArgument(1);
                waiting = i.getArgument(2);
            }
            return null;
        });
    }

    /** Escribe en el chat la respuesta a {@code key}. */
    void answer(String key, String text) {
        assertEquals(key, question);
        question = null;
        withServer(() -> waiting.accept(text));
    }

    private PlayerInventory carried() {
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> bag.clone());
        when(inv.getItemInMainHand()).thenAnswer(i -> bag[0]);
        when(inv.getContents()).thenAnswer(i -> bag.clone());
        doAnswer(i -> {
            System.arraycopy(i.<ItemStack[]>getArgument(0), 0, bag, 0, bag.length);
            return null;
        }).when(inv).setStorageContents(any());
        doAnswer(i -> bag[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        doAnswer(i -> bag[0] = i.getArgument(1)).when(inv).setItem(any(EquipmentSlot.class), any());
        when(inv.addItem(any(ItemStack[].class))).thenAnswer(i -> {
            HashMap<Integer, ItemStack> left = new HashMap<>();
            for (Object o : i.getArguments()) {
                int free = 0;
                while (free < bag.length && bag[free] != null && bag[free].getAmount() > 0) {
                    free++;
                }
                if (free < bag.length) {
                    bag[free] = (ItemStack) o;
                } else {
                    left.put(left.size(), (ItemStack) o);
                }
            }
            return left;
        });
        return inv;
    }

    private static Object plain(Object value) {
        return value instanceof Component c ? PlainTextComponentSerializer.plainText().serialize(c) : value;
    }

    BoardDef board(String id) {
        return settings.boards().get(id);
    }

    /** El granjero de fábrica, con ese tablero. */
    static TraderDef farmer(String board) {
        TraderDef t = Fixtures.trader("farmer");
        return new TraderDef(t.id(), t.displayName(), t.category(), t.faction(), t.level(), t.stock(), t.tradeIds(),
                t.rotation(), t.dialogue(), t.body(), t.fallbackBody(), t.spawn(), board);
    }

    void withServer(Runnable action) {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<MenuIcons> icons = mockStatic(MenuIcons.class, Mockito.CALLS_REAL_METHODS)) {
            bukkit.when(() -> Bukkit.createInventory(ArgumentMatchers.<InventoryHolder>any(), anyInt(),
                    any(Component.class))).thenAnswer(i -> inventory());
            icons.when(() -> MenuIcons.icon(any(), any(), any())).thenAnswer(i -> item(i.getArgument(0) + " "
                    + plain(i.getArgument(1)) + " " + i.<List<Component>>getArgument(2).stream().map(Screen::plain).toList()));
            icons.when(() -> MenuIcons.withLore(any(), any())).thenAnswer(i -> item(i.getArgument(0) + " "
                    + i.<List<Component>>getArgument(1).stream().map(Screen::plain).toList()));
            icons.when(() -> MenuIcons.named(any(), any(), any())).thenAnswer(i -> item(i.getArgument(0) + " "
                    + plain(i.getArgument(1)) + " " + i.<List<Component>>getArgument(2).stream().map(Screen::plain).toList()));
            icons.when(() -> MenuIcons.glow(any())).thenAnswer(i -> item(i.getArgument(0) + " (brilla)"));
            action.run();
        }
    }

    private static ItemStack item(String text) {
        ItemStack item = mock(ItemStack.class);
        when(item.toString()).thenReturn(text);
        return item;
    }

    private Inventory inventory() {
        Map<Integer, String> slots = new TreeMap<>();
        shown = slots;
        return mock(Inventory.class, i -> {
            if (i.getMethod().getName().equals("clear")) {
                slots.clear();
            } else if (i.getMethod().getName().equals("setItem") && i.getArgument(1) != null) {
                slots.put(i.getArgument(0), i.getArgument(1).toString());
            }
            return null;
        });
    }

    void open(Supplier<InventoryGUI> menu) {
        withServer(() -> menu.get().open());
    }

    InventoryGUI current() {
        return GUIListener.getActiveGUI(player);
    }

    void click(int slot) {
        click(slot, ClickType.LEFT);
    }

    void click(int slot, ClickType type) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getClick()).thenReturn(type);
        when(event.getRawSlot()).thenReturn(slot);
        withServer(() -> current().handleClick(event));
        Mockito.verify(event).setCancelled(true);
    }

    /** Lo que hay en una casilla; vacío si no hay nada. */
    String at(int slot) {
        return shown.getOrDefault(slot, "");
    }
}
