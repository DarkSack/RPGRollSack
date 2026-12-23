package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

class AdminMenusTest {

    @TempDir
    Path data;
    Screen screen;

    @BeforeEach
    void setUp() {
        screen = new Screen(BoardMenuTest.YAML, data);
        allow("edit", "spawn", "restock");
    }

    void allow(String... permissions) {
        for (String p : permissions) {
            when(screen.player.hasPermission("rpgtraders.admin." + p)).thenReturn(true);
        }
    }

    TraderDef trader(String id) {
        return screen.shop.registry.any(id).orElseThrow();
    }

    TradeDef trade(String id) {
        return screen.shop.registry.trade(id).orElseThrow();
    }

    void openTrader(String id) {
        screen.open(() -> new AdminTraderMenu(screen.player, screen.services, id));
    }

    void openTrades(String id, boolean adding) {
        screen.open(() -> new AdminTradesMenu(screen.player, screen.services, id, adding));
    }

    void openTrade(String trader, String id) {
        screen.open(() -> new AdminTradeMenu(screen.player, screen.services, trader, id));
    }

    int slotOf(String text) {
        return screen.shown.entrySet().stream().filter(e -> e.getValue().contains(text)).findFirst().orElseThrow().getKey();
    }

    long listed() {
        return screen.shown.keySet().stream().filter(i -> i < PagedMenu.PAGE).count();
    }

    Map<String, String> disk() throws IOException {
        Map<String, String> out = new TreeMap<>();
        try (Stream<Path> files = Files.walk(data)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                out.put(f.toString(), Files.readString(f));
            }
        }
        return out;
    }

    @Test
    void theListShowsEveryoneAndOpensThem() {
        screen.services.editor().enable("farmer", false);
        screen.open(() -> new AdminMenu(screen.player, screen.services, 0));
        assertEquals(screen.shop.registry.all().size(), listed());
        assertShows(screen.at(slotOf("[id, farmer]")), "editor.switched_off");
        assertShows(screen.at(slotOf("[id, blacksmith]")), "editor.switched_on");
        screen.click(slotOf("[id, farmer]"));
        assertInstanceOf(AdminTraderMenu.class, screen.current());
        screen.click(AdminTraderMenu.BACK);
        assertInstanceOf(AdminMenu.class, screen.current());
    }

    @Test
    void creatingAsksForTheIdAndOpensIt() {
        screen.open(() -> new AdminMenu(screen.player, screen.services, 0));
        screen.click(AdminMenu.CREATE);
        screen.answer("editor.ask_id", "Mi Tienda");
        verify(screen.lang).send(eq(screen.player), eq("editor.failed"), eq("error"), contains("mi tienda"));
        assertInstanceOf(AdminMenu.class, screen.current());
        screen.click(AdminMenu.CREATE);
        screen.answer("editor.ask_id", "Mi_tienda");
        assertInstanceOf(AdminTraderMenu.class, screen.current());
        assertTrue(trader("mi_tienda").enabled());
    }

    @Test
    void nameFactionAndBoard() {
        openTrader("farmer");
        screen.click(AdminTraderMenu.NAME);
        screen.answer("editor.ask_name", "&aDoña Rosa");
        assertEquals("&aDoña Rosa", trader("farmer").displayName());
        assertInstanceOf(AdminTraderMenu.class, screen.current());
        assertShows(screen.at(AdminTraderMenu.NAME), "Doña Rosa");

        assertNull(trader("farmer").faction());
        screen.click(AdminTraderMenu.FACTION);
        assertEquals("gremio_subterraneo", trader("farmer").faction());
        screen.click(AdminTraderMenu.FACTION);
        assertNull(trader("farmer").faction());

        List<String> seen = new ArrayList<>();
        for (int i = 0; i <= screen.settings.boards().size(); i++) {
            screen.click(AdminTraderMenu.BOARD);
            seen.add(trader("farmer").board());
        }
        assertTrue(seen.contains(null), seen.toString());
        assertTrue(seen.containsAll(screen.settings.boards().keySet()), seen.toString());
    }

    @Test
    void turningOffTakesTwoClicksInARow() {
        openTrader("farmer");
        screen.click(AdminTraderMenu.ENABLED);
        assertTrue(trader("farmer").enabled());
        assertShows(screen.at(AdminTraderMenu.ENABLED), "editor.sure");
        screen.click(AdminTraderMenu.FACTION);
        screen.click(AdminTraderMenu.ENABLED);
        assertTrue(trader("farmer").enabled(), "otro clic en medio la anula");
        screen.click(AdminTraderMenu.ENABLED);
        assertFalse(trader("farmer").enabled());
        screen.click(AdminTraderMenu.PLACE);
        verify(screen.spawns, never()).place(any(), any());
        screen.click(AdminTraderMenu.ENABLED);
        assertTrue(trader("farmer").enabled());
    }

    @Test
    void placingAndRestockingNeedTheirOwnPermission() {
        when(screen.spawns.place(any(), any())).thenReturn(Optional.empty());
        when(screen.player.hasPermission("rpgtraders.admin.spawn")).thenReturn(false);
        openTrader("farmer");
        screen.click(AdminTraderMenu.PLACE);
        verify(screen.spawns, never()).place(any(), any());
        allow("spawn");
        screen.click(AdminTraderMenu.PLACE);
        verify(screen.spawns).place(trader("farmer"), screen.player.getLocation());
        verify(screen.lang).send(screen.player, "admin.spawn_failed", "trader", trader("farmer").displayName());
        screen.click(AdminTraderMenu.RESTOCK);
        verify(screen.lang).send(screen.player, "admin.restocked", "trader", trader("farmer").displayName());
    }

    @Test
    void addingAndRemovingTrades() {
        openTrader("farmer");
        screen.click(AdminTraderMenu.TRADES);
        assertInstanceOf(AdminTradesMenu.class, screen.current());
        assertEquals(5, listed(), "el suyo y los de la rotación");
        screen.click(AdminTradesMenu.ADD);
        assertEquals(PagedMenu.PAGE, listed(), "hay para más de una página");
        assertTrue(screen.shown.values().stream().noneMatch(s -> s.contains("[id, farmer_wheat]")));
        screen.click(slotOf("[id, blacksmith_pickaxe]"));
        assertEquals(List.of("farmer_wheat", "blacksmith_pickaxe"), trader("farmer").tradeIds());
        assertInstanceOf(AdminTradesMenu.class, screen.current(), "se queda para añadir más");
        assertTrue(screen.shown.values().stream().noneMatch(s -> s.contains("[id, blacksmith_pickaxe]")));
        screen.click(AdminTradesMenu.ADD);
        screen.click(slotOf("[id, blacksmith_pickaxe]"));
        assertInstanceOf(AdminTradeMenu.class, screen.current());
        screen.click(AdminTradeMenu.REMOVE);
        assertInstanceOf(AdminTradesMenu.class, screen.current());
        assertEquals(List.of("farmer_wheat"), trader("farmer").tradeIds());
        assertTrue(Files.exists(data.resolve("trades/blacksmith_pickaxe.yml")));
        openTrade("farmer", "farmer_bread");
        screen.click(AdminTradeMenu.REMOVE);
        assertEquals(List.of("farmer_carrot", "farmer_potato", "farmer_beetroot"), trader("farmer").rotation().pool());
    }

    @Test
    void aNewTradeSellsWhatIsInTheHand() {
        openTrades("farmer", false);
        screen.click(AdminTradesMenu.NEW);
        verify(screen.lang).send(screen.player, "editor.empty_hand");
        screen.bag[0] = Stacks.own(Material.PAPER, "bolsa", 3);
        screen.click(AdminTradesMenu.NEW);
        screen.answer("editor.ask_id", "bolsa_a_cien");
        TradeDef t = trade("bolsa_a_cien");
        assertEquals("traders:bolsa", t.result().getFirst().ref().toString());
        assertEquals(3, t.result().getFirst().amount());
        assertEquals(100, t.price().base());
        assertEquals(Direction.SELL_TO_PLAYER, t.direction());
        assertTrue(trader("farmer").tradeIds().contains("bolsa_a_cien"));
        assertEquals(3, screen.bag[0].getAmount(), "no se gasta");
        assertInstanceOf(AdminTradeMenu.class, screen.current());
    }

    @Test
    void theSlotsCopyWhatIsInTheHand() {
        openTrade("cave_goblin", "cave_goblin_iron");
        TradeDef before = trade("cave_goblin_iron");
        screen.bag[0] = Stacks.plain(Material.BREAD, 5);
        screen.click(AdminTradeMenu.COSTS + 2);
        assertEquals(before.costs().size() + 1, trade("cave_goblin_iron").costs().size());
        assertEquals("minecraft:bread", trade("cave_goblin_iron").costs().getLast().ref().toString());
        assertEquals(5, trade("cave_goblin_iron").costs().getLast().amount());
        screen.click(AdminTradeMenu.COSTS);
        assertEquals("minecraft:bread", trade("cave_goblin_iron").costs().getFirst().ref().toString());

        screen.bag[0] = Stacks.renamed(Material.STONE, 1);
        screen.click(AdminTradeMenu.COSTS);
        verify(screen.lang).send(screen.player, "editor.unknown_item");
        assertEquals("minecraft:bread", trade("cave_goblin_iron").costs().getFirst().ref().toString());

        // Un libro con dos encantamientos o una caja con cosas dentro: sin nombre ni marca, pero no saldría igual.
        ItemStack full = Stacks.plain(Material.SHULKER_BOX, 1);
        when(full.isSimilar(any())).thenReturn(false);
        screen.bag[0] = full;
        screen.click(AdminTradeMenu.COSTS);
        verify(screen.lang, times(2)).send(screen.player, "editor.unknown_item");
        assertEquals("minecraft:bread", trade("cave_goblin_iron").costs().getFirst().ref().toString());

        screen.bag[0] = null;
        screen.click(AdminTradeMenu.COSTS);
        assertEquals(before.costs().size(), trade("cave_goblin_iron").costs().size());
        // Sin nada que dar no es un intercambio: el parser lo para y todo sigue igual.
        screen.click(AdminTradeMenu.RESULT);
        verify(screen.lang).send(eq(screen.player), eq("editor.failed"), eq("error"), contains("result"));
        assertEquals(before.result(), trade("cave_goblin_iron").result());
    }

    @Test
    void priceUsesAndDirection() {
        openTrade("blacksmith", "blacksmith_pickaxe");
        TradeDef before = trade("blacksmith_pickaxe");
        screen.click(AdminTradeMenu.PRICE);
        screen.answer("editor.ask_price", "12,5");
        assertEquals(12.5, trade("blacksmith_pickaxe").price().base());
        assertTrue(trade("blacksmith_pickaxe").price().min() <= 12.5, "si no, el precio nuevo no se vería");
        assertTrue(trade("blacksmith_pickaxe").price().max() >= 12.5);
        screen.click(AdminTradeMenu.PRICE);
        screen.answer("editor.ask_price", "mucho");
        verify(screen.lang).send(screen.player, "editor.bad_number", "value", "mucho");
        screen.click(AdminTradeMenu.PRICE);
        screen.answer("editor.ask_price", "-3");
        assertEquals(12.5, trade("blacksmith_pickaxe").price().base());
        assertInstanceOf(AdminTradeMenu.class, screen.current());

        screen.click(AdminTradeMenu.USES);
        screen.answer("editor.ask_uses", "7");
        assertEquals(7, trade("blacksmith_pickaxe").maxUses());

        screen.click(AdminTradeMenu.DIRECTION);
        assertEquals(Direction.BUY_FROM_PLAYER, trade("blacksmith_pickaxe").direction());
        assertEquals(before.result(), trade("blacksmith_pickaxe").costs());
        assertEquals(before.costs(), trade("blacksmith_pickaxe").result());
    }

    /** Una moneda vale siempre lo mismo: al cambiar su precio, sigue siendo fijo. */
    @Test
    void aFixedPriceStaysFixed() {
        openTrade("blacksmith", "blacksmith_coin_plata");
        screen.click(AdminTradeMenu.PRICE);
        screen.answer("editor.ask_price", "20");
        assertEquals(20, trade("blacksmith_coin_plata").price().min());
        assertEquals(20, trade("blacksmith_coin_plata").price().base());
        assertEquals(20, trade("blacksmith_coin_plata").price().max());
    }

    /** El permiso se mira en cada cambio: quitárselo a alguien con el menú abierto basta. */
    @Test
    void withoutPermissionNothingChanges() throws IOException {
        screen.bag[0] = Stacks.plain(Material.BREAD, 1);
        openTrader("farmer");
        screen.click(AdminTraderMenu.NAME);
        when(screen.player.hasPermission(anyString())).thenReturn(false);
        Map<String, String> before = disk();
        screen.answer("editor.ask_name", "Pirata");
        for (int slot = 0; slot < 27; slot++) {
            openTrader("farmer");
            screen.click(slot);
            screen.click(slot);
        }
        for (int slot : new int[]{0, AdminTradesMenu.ADD, AdminTradesMenu.NEW}) {
            openTrades("farmer", false);
            screen.click(slot);
            openTrades("farmer", true);
            screen.click(slot);
        }
        for (int slot = 0; slot < 54; slot++) {
            openTrade("farmer", "farmer_wheat");
            screen.click(slot);
        }
        screen.open(() -> new AdminMenu(screen.player, screen.services, 0));
        screen.click(AdminMenu.CREATE);
        assertEquals(before, disk());
        verify(screen.spawns, never()).place(any(), any());
    }

    @Test
    void numbersThatAreNotPricesOrUsesAreRejected() {
        openTrade("blacksmith", "blacksmith_pickaxe");
        TradeDef before = trade("blacksmith_pickaxe");
        for (String n : List.of("NaN", "Infinity", "-Infinity", "-1")) {
            screen.click(AdminTradeMenu.PRICE);
            screen.answer("editor.ask_price", n);
            screen.click(AdminTradeMenu.USES);
            screen.answer("editor.ask_uses", n);
            assertEquals(before, trade("blacksmith_pickaxe"), n);
        }
        screen.click(AdminTradeMenu.USES);
        screen.answer("editor.ask_uses", "0,5");
        assertEquals(before, trade("blacksmith_pickaxe"), "medio uso no es sin límite");
        screen.click(AdminTradeMenu.PRICE);
        screen.answer("editor.ask_price", "1e308");
        double asked = screen.shop.pricing.price(new com.sack.rpgroll.traders.model.TraderVisit(trader("blacksmith"), null),
                trade("blacksmith_pickaxe"), new com.sack.rpgroll.traders.pricing.Customer(Screen.ANA, 0, null)).orElse(0);
        assertTrue(asked <= screen.shop.settings.maxPrice(), "se recorta: " + asked);
    }
}
