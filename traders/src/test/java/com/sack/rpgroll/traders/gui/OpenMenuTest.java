package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.TradeParser;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Consumer;

/** La confirmación ya está abierta y algo cambia: la siguiente pulsación no cobra. */
class OpenMenuTest {

    final Screen screen = new Screen("");

    @BeforeEach
    void setUp() {
        screen.money.balance.put(Screen.ANA, 1000.0);
        screen.bag[0] = Stacks.plain(Material.IRON_INGOT, 9);
    }

    static YamlConfiguration bundled(String file, Consumer<YamlConfiguration> change) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(Files.readString(Path.of("src/main/resources/" + file)));
        change.accept(c);
        return c;
    }

    void open(TradeDef trade, UUID instance) {
        screen.open(() -> new ConfirmMenu(screen.player, screen.services,
                new TraderVisit(screen.shop.registry.trader("blacksmith").orElseThrow(), instance), trade));
    }

    void nothingCharged() {
        screen.click(ConfirmMenu.CONFIRM);
        assertEquals(1000.0, screen.money.of(Screen.ANA));
        assertEquals(9, screen.bag[0].getAmount());
    }

    TradeDef pickaxe() {
        return screen.shop.registry.trade("blacksmith_pickaxe").orElseThrow();
    }

    /** Sin esta prueba, las demás pasarían también con un menú que nunca cobra. */
    @Test
    void whileNothingChangesItCharges() {
        open(pickaxe(), UUID.randomUUID());
        screen.click(ConfirmMenu.CONFIRM);
        assertEquals(880.0, screen.money.of(Screen.ANA));
    }

    /** Con «no te alcanza» a secas parecía que no se había cobrado nada. */
    @Test
    void whatWasDoneIsSaidWhenItFallsShort() {
        open(pickaxe(), null);
        screen.click(ConfirmMenu.EIGHT);
        screen.click(ConfirmMenu.CONFIRM);
        assertEquals(1000.0 - 3 * 120, screen.money.of(Screen.ANA));
        verify(screen.lang).send(screen.player, "outcome.partial", "done", 3, "times", 8);
        verify(screen.lang).send(screen.player, "outcome.no_stock");
    }

    @Test
    void thePermissionIsLost() throws Exception {
        TradeDef vip = new TradeParser().parse(bundled("trades/blacksmith_pickaxe.yml", c -> c.set("requires.permission", "vip")));
        screen.shop.put(vip);
        screen.shop.permissions.add("vip");
        open(vip, null);
        screen.shop.permissions.clear();
        nothingCharged();
    }

    @Test
    void theTraderIsSwitchedOff() throws Exception {
        open(pickaxe(), null);
        screen.shop.put(new TraderParser().parse(bundled("traders/blacksmith.yml", c -> c.set("enabled", false))));
        nothingCharged();
    }

    /** Se fue, o el jugador está en otro mundo. Su stock ya se olvidó: vendería otra vez lo agotado. */
    @Test
    void theTraderIsNoLongerThere() {
        open(pickaxe(), UUID.randomUUID());
        screen.shop.attends = (visit, at) -> false;
        nothingCharged();
        verify(screen.lang).send(screen.player, "outcome.not_offered");
        verify(screen.player, atLeastOnce()).closeInventory();
    }
}
