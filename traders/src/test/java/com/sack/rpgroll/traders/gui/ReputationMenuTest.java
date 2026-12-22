package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.reputation.FactionLink;
import com.sack.rpgroll.traders.reputation.Target;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

class ReputationMenuTest {

    static final UUID ANA = new UUID(0, 1);
    static final Target GOBLIN = Target.trader("cave_goblin");
    static final Target GUILD = Target.faction("gremio_subterraneo");

    final Shop shop = new Shop();
    final Player player = mock(Player.class);
    /** Cada mensaje es su clave con sus datos: «reputation.points [points, 3]». */
    final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() != Component.class ? null
            : Component.text(Arrays.stream(i.getRawArguments()).map(a -> a instanceof Object[] o
            ? Arrays.toString(o) : String.valueOf(a)).reduce((a, b) -> a + " " + b).orElse("")));
    final TradersServices services = new TradersServices(shop.registry, null, null, null, null, null, null, null, null, null,
            null, null, lang, null, null, null, null, shop.reputation, null, null, null, null, null, Runnable::run);
    /** Casilla → nombre y líneas de lo que hay en ella. */
    final Map<Integer, String> shown = new TreeMap<>();

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(ANA);
        TradersMenus.register("", false);
    }

    ReputationMenu open(int page, ClickType click, int slot) {
        shown.clear();
        Inventory inventory = mock(Inventory.class, i -> {
            if (i.getMethod().getName().equals("setItem") && i.getArgument(1) != null) {
                shown.put(i.getArgument(0), i.getArgument(1).toString());
            }
            return null;
        });
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<MenuIcons> icons = mockStatic(MenuIcons.class, Mockito.CALLS_REAL_METHODS)) {
            bukkit.when(() -> Bukkit.createInventory(org.mockito.ArgumentMatchers.<InventoryHolder>any(), anyInt(), any(Component.class)))
                    .thenReturn(inventory);
            icons.when(() -> MenuIcons.icon(any(), any(), any())).thenAnswer(i -> {
                String text = i.getArgument(0) + " " + ((TextComponent) i.getArgument(1)).content() + " "
                        + i.<List<Component>>getArgument(2).stream().map(c -> ((TextComponent) c).content()).toList();
                ItemStack item = mock(ItemStack.class);
                when(item.toString()).thenReturn(text);
                return item;
            });
            ReputationMenu menu = new ReputationMenu(player, services, page);
            menu.build();
            if (click != null) {
                InventoryClickEvent event = mock(InventoryClickEvent.class);
                when(event.getClick()).thenReturn(click);
                when(event.getRawSlot()).thenReturn(slot);
                menu.handleClick(event);
                Mockito.verify(event).setCancelled(true);
            }
            return menu;
        }
    }

    void open() {
        open(0, null, 0);
    }

    @Test
    void factionsFirstAndEachGroupFromBestToWorst() {
        shop.put(new FactionDef("otra", "Otra", null));
        shop.reputation.set(ANA, GOBLIN, 5);
        shop.reputation.set(ANA, Target.trader("blacksmith"), 700);
        shop.reputation.set(ANA, GUILD, -20);
        shop.reputation.set(ANA, Target.faction("otra"), 1);
        shop.reputation.set(ANA, Target.trader("retirado"), 9000);
        open();
        assertTrue(shown.get(0).contains("Otra"), shown.toString());
        assertTrue(shown.get(1).contains(services.name(GUILD)), shown.toString());
        assertTrue(shown.get(2).contains(services.name(Target.trader("blacksmith"))), shown.toString());
        assertTrue(shown.get(3).contains(services.name(GOBLIN)), shown.toString());
        assertFalse(shown.containsKey(4));
        assertTrue(shown.get(2).startsWith("IRON_INGOT"), shown.toString());
    }

    @Test
    void withNobodyThereIsANotice() {
        open();
        assertTrue(shown.get(22).contains("reputation.empty"), shown.toString());
        assertEquals(java.util.Set.of(22, ReputationMenu.BACK), shown.keySet());
    }

    @Test
    void anEntryTellsLevelPointsAndWhatIsMissing() {
        shop.reputation.set(ANA, GOBLIN, 60.5);
        open();
        for (String part : List.of("reputation.level [level, &fNeutral]", "reputation.points [points, 60]",
                "reputation.next [points, 140, level, &aConocido]", "reputation.discount [percent, 2]")) {
            assertTrue(shown.get(0).contains(part), part + " en " + shown.get(0));
        }
        shop.reputation.set(ANA, GOBLIN, 10_000);
        open();
        assertFalse(shown.get(0).contains("reputation.next"), shown.get(0));
        shop.reputation.set(ANA, GOBLIN, 0);
        open();
        assertFalse(shown.get(0).contains("reputation.discount"), shown.get(0));
    }

    @Test
    void aClosedLevelTellsHowItIsRecovered() {
        shop.reputation.set(ANA, GOBLIN, -150);
        open();
        assertTrue(shown.get(0).contains("reputation.recovers [points, 10]"), shown.get(0));
        shop.reputationSettings = Settings.reputation("recovery-per-day: 0");
        open();
        assertTrue(shown.get(0).contains("shop.hostile"), shown.get(0));
        assertFalse(shown.get(0).contains("reputation.recovers"), shown.get(0));
    }

    @Test
    void theDiscountOfALinkedFactionIsOfAscension() {
        shop.put(new FactionDef("gremio_subterraneo", "Gremio", "kingdom"));
        shop.reputation.set(ANA, GUILD, 60);
        shop.reputation.link(new FactionLink() {
            @Override
            public boolean exists(String faction) {
                return faction.equals("kingdom");
            }

            @Override
            public void add(UUID player, String faction, int points) {
            }
        });
        open();
        assertTrue(shown.get(0).contains("reputation.ascension"), shown.get(0));
        assertFalse(shown.get(0).contains("reputation.discount"), shown.get(0));
    }

    @Test
    void arrowsOnlyWhenThereIsAnotherPage() {
        for (int i = 0; i < 46; i++) {
            shop.put(new FactionDef("f" + i, "F" + i, null));
            shop.reputation.set(ANA, Target.faction("f" + i), 100 - i);
        }
        open();
        assertTrue(shown.containsKey(ReputationMenu.NEXT));
        assertFalse(shown.containsKey(ReputationMenu.PREVIOUS));
        open(1, null, 0);
        assertTrue(shown.get(0).contains("F45"), shown.toString());
        assertFalse(shown.containsKey(1));
        assertTrue(shown.containsKey(ReputationMenu.PREVIOUS));
        assertFalse(shown.containsKey(ReputationMenu.NEXT));
    }

    @Test
    void onlyLeftClickGoesBack() {
        open(0, ClickType.RIGHT, ReputationMenu.BACK);
        Mockito.verify(player, Mockito.never()).openInventory(any(Inventory.class));
        open(0, ClickType.LEFT, ReputationMenu.BACK);
        Mockito.verify(player).openInventory(any(Inventory.class));
    }
}
