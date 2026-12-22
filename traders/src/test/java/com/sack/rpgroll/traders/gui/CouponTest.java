package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.TradeParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** El cupón en la confirmación: se pone y se quita, y el precio que se ve es el que se paga. */
class CouponTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    CouponTest() {
        screen.own = Settings.items("""
                items:
                  diez: { kind: COUPON, material: PAPER, discount: 0.10 }
                  veinte: { kind: COUPON, material: PAPER, discount: 0.20 }
                """);
        screen.money.balance.put(Screen.ANA, 1000.0);
        screen.bag[0] = Stacks.plain(Material.IRON_INGOT, 9);
    }

    void confirm(String trader, String trade) {
        screen.open(() -> new ConfirmMenu(screen.player, screen.services,
                new TraderVisit(screen.shop.registry.trader(trader).orElseThrow(), null), Fixtures.trade(trade)));
    }

    @Test
    void theBestOneIsAppliedAndSpent() {
        screen.bag[1] = Stacks.own(Material.PAPER, "diez", 1);
        screen.bag[2] = Stacks.own(Material.PAPER, "veinte", 2);
        confirm("blacksmith", "blacksmith_pickaxe");
        assertShows(screen.at(ConfirmMenu.OFFER), "120.0$");
        assertShows(screen.at(ConfirmMenu.COUPON), "confirm.coupon [percent, 20]", "confirm.coupon_use");
        screen.click(ConfirmMenu.COUPON);
        assertShows(screen.at(ConfirmMenu.OFFER), "96.0$");
        assertShows(screen.at(ConfirmMenu.COUPON), "confirm.coupon_used", "(brilla)");
        screen.click(ConfirmMenu.COUPON);
        assertShows(screen.at(ConfirmMenu.OFFER), "120.0$");
        screen.click(ConfirmMenu.COUPON);
        screen.click(ConfirmMenu.CONFIRM);
        assertEquals(904.0, screen.money.of(Screen.ANA));
        assertEquals(1, screen.bag[2].getAmount());
        assertEquals(1, screen.bag[1].getAmount());
    }

    @Test
    void onlyForBuyingWithMoneyAndCarryingOne() {
        confirm("blacksmith", "blacksmith_pickaxe");
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
        screen.bag[1] = Stacks.own(Material.PAPER, "veinte", 1);
        confirm("farmer", "farmer_wheat");
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
        confirm("cave_goblin", "cave_goblin_iron");
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
        screen.click(ConfirmMenu.COUPON);
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
    }

    /** Con min igual a max el precio no baja: el cupón se gastaría por nada (banco de la fase 7). */
    @Test
    void notOfferedWhereItLowersNothing() throws Exception {
        screen.bag[1] = Stacks.own(Material.PAPER, "veinte", 1);
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(Files.readString(Path.of("src/main/resources/trades/blacksmith_pickaxe.yml")));
        c.set("price.min", c.getDouble("price.base"));
        c.set("price.max", c.getDouble("price.base"));
        TradeDef fixed = new TradeParser().parse(c);
        screen.open(() -> new ConfirmMenu(screen.player, screen.services,
                new TraderVisit(screen.shop.registry.trader("blacksmith").orElseThrow(), null), fixed));
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
        screen.click(ConfirmMenu.COUPON);
        screen.click(ConfirmMenu.CONFIRM);
        assertEquals(1, screen.bag[1].getAmount());
    }

    /** Se usó o se soltó con el menú abierto. */
    @Test
    void theOneNoLongerCarriedStopsCounting() {
        screen.bag[1] = Stacks.own(Material.PAPER, "veinte", 1);
        confirm("blacksmith", "blacksmith_pickaxe");
        screen.click(ConfirmMenu.COUPON);
        screen.bag[1] = null;
        screen.click(ConfirmMenu.ONE);
        assertShows(screen.at(ConfirmMenu.OFFER), "120.0$");
        assertFalse(screen.shown.containsKey(ConfirmMenu.COUPON));
    }
}
