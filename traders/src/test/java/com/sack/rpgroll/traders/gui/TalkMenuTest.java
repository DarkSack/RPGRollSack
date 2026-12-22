package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.model.TalkDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.List;

class TalkMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    static TraderVisit talker(TalkDef... talk) {
        TraderDef t = Fixtures.trader("farmer");
        return new TraderVisit(new TraderDef(t.id(), t.displayName(), t.category(), t.faction(), t.level(), t.stock(),
                t.tradeIds(), t.rotation(), t.dialogue(), t.body(), t.fallbackBody(), t.spawn(), null, List.of(talk), java.util.Map.of(), true), null);
    }

    void shop(TraderVisit visit) {
        screen.open(() -> new ShopMenu(screen.player, screen.services, visit, 0));
    }

    @Test
    void itAnswersWhatIsAsked() {
        when(screen.player.getName()).thenReturn("Ana");
        shop(talker(new TalkDef("¿Y el trigo?", List.of("&7Crece, {player}.\n&7Despacio.")), new TalkDef("¿Y tú?", List.of("Bien."))));
        screen.click(ShopMenu.TALK);
        assertInstanceOf(TalkMenu.class, screen.current());
        assertShows(screen.at(10), "¿Y el trigo?");
        assertShows(screen.at(11), "¿Y tú?");
        assertFalse(screen.shown.containsKey(12));
        screen.click(10);
        assertShows(screen.at(TalkMenu.SPEAKER), "Crece, Ana.", "Despacio.");
        screen.click(TalkMenu.BACK);
        assertInstanceOf(ShopMenu.class, screen.current());
    }

    @Test
    void whoHasNothingToSayHasNoButton() {
        shop(talker());
        assertFalse(screen.shown.containsKey(ShopMenu.TALK));
        screen.click(ShopMenu.TALK);
        assertInstanceOf(ShopMenu.class, screen.current());
    }

    @Test
    void onlyLeftClickAndAHostileOneDoesNotGoBackToTheShop() {
        TraderVisit visit = talker(new TalkDef("a", List.of("respuesta")));
        screen.open(() -> new TalkMenu(screen.player, screen.services, visit));
        screen.click(10, ClickType.RIGHT);
        assertFalse(screen.at(TalkMenu.SPEAKER).contains("respuesta"));
        screen.shop.reputation.set(Screen.ANA, Target.trader("farmer"), -900);
        screen.click(TalkMenu.BACK);
        verify(screen.player).closeInventory();
    }
}
