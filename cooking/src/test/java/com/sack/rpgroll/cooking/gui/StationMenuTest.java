package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StationMenuTest {

    @Test
    void whatCanBeCookedGoesFirst() {
        Screen s = new Screen(Live.stack(own("cinnamon_bark"), 9));
        s.openStation(StationKind.MORTAR);
        assertTrue(s.at(0).contains("cinnamon_powder") && s.at(0).contains("(brilla)"), s.at(0));
        assertTrue(s.at(0).contains("station.cook"), s.at(0));
        assertTrue(s.at(1).contains("station.lacks"), s.at(1));
        assertFalse(s.at(1).contains("(brilla)"), s.at(1));
    }

    @Test
    void possibleOpensAmountAndImpossibleItsRecipe() {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 9));
        s.openStation(StationKind.MILL);
        s.click(s.slotOf("flour"));
        assertInstanceOf(AmountMenu.class, s.current());
        Screen other = new Screen();
        other.openStation(StationKind.MILL);
        other.click(other.slotOf("flour"));
        assertInstanceOf(RecipeMenu.class, other.current());
        other.click(RecipeMenu.BACK);
        assertInstanceOf(StationMenu.class, other.current());
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = {"SHIFT_LEFT", "NUMBER_KEY", "DOUBLE_CLICK", "RIGHT", "SWAP_OFFHAND", "DROP"})
    void otherClicksDoNothing(ClickType type) {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 9), Live.stack(own("mc:water_bucket"), 1));
        Station mill = s.openStation(StationKind.MILL);
        long revision = mill.state().revision();
        s.click(StationMenu.OUTPUTS, type);
        s.click(0, type);
        s.clickBag(0, type);
        assertInstanceOf(StationMenu.class, s.current());
        assertEquals(revision, mill.state().revision());
    }

    /** Dos con la misma estación abierta: uno recoge, y el otro lo ve y no lo recoge otra vez. */
    @Test
    void twoPlayersSeeTheSameAndOnlyOneTakesIt() {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 2));
        Station mill = s.openStation(StationKind.MILL);
        Player other = s.player(Live.inventory(null, null));
        s.open(() -> new StationMenu(other, s.services, mill));
        s.withServer(() -> {
            s.world.service.enqueue(s.player, mill, s.world.content.recipe("flour").orElseThrow(), 1);
            s.world.run(400);
        });
        assertTrue(s.at(other, StationMenu.OUTPUTS).contains("flour"), s.at(other, StationMenu.OUTPUTS));
        s.click(StationMenu.OUTPUTS);
        assertEquals("", s.at(other, StationMenu.OUTPUTS));
        assertEquals(Map.of(own("flour"), 2), Live.count(s.bag.getStorageContents()));
    }

    @Test
    void takesEverything() {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 2));
        Station mill = s.openStation(StationKind.MILL);
        s.withServer(() -> {
            s.world.service.enqueue(s.player, mill, s.world.content.recipe("flour").orElseThrow(), 1);
            s.world.run(400);
        });
        s.click(StationMenu.TAKE_ALL);
        assertEquals(Map.of(own("flour"), 2, own("bran"), 1), Live.count(s.bag.getStorageContents()));
    }

    @Test
    void bagClicksFillTheStation() {
        Screen s = new Screen(Live.stack(own("mc:water_bucket"), 1), Live.stack(own("ladle"), 1));
        Station pot = s.openStation(StationKind.POT);
        s.clickBag(0, ClickType.LEFT);
        s.clickBag(1, ClickType.LEFT);
        assertEquals(3, pot.state().water());
        assertTrue(s.at(StationMenu.WATER).contains("station.water [amount, 3"), s.at(StationMenu.WATER));
        assertTrue(s.at(StationMenu.UTENSIL).contains("ladle"), s.at(StationMenu.UTENSIL));
        s.click(StationMenu.UTENSIL);
        assertNull(pot.state().utensil());
        assertEquals(Map.of(own("mc:bucket"), 1, own("ladle"), 1), Live.count(s.bag.getStorageContents()));
    }

    /** Un pedido parado dice qué le falta. */
    @Test
    void tellsWhyItWaits() {
        Screen s = new Screen(Live.stack(own("mc:sugar"), 9));
        s.world.heat = Heat.NONE;
        Station pot = s.openStation(StationKind.POT);
        s.withServer(() -> s.world.service.enqueue(s.player, pot, s.world.content.recipe("refined_sugar").orElseThrow(), 2));
        assertTrue(s.at(StationMenu.RUNNING).contains("station.wait.water"), s.at(StationMenu.RUNNING));
        s.bag.setItem(5, Live.stack(own("mc:water_bucket"), 1));
        s.clickBag(5, ClickType.LEFT);
        assertTrue(s.at(StationMenu.RUNNING).contains("station.wait.heat"), s.at(StationMenu.RUNNING));
        s.click(StationMenu.CANCEL);
        assertEquals(0, pot.state().queue().size());
    }

    @Test
    void progressMoves() {
        Screen s = new Screen(Live.stack(own("mc:wheat"), 2));
        Station mill = s.openStation(StationKind.MILL);
        s.withServer(() -> s.world.service.enqueue(s.player, mill, s.world.content.recipe("flour").orElseThrow(), 1));
        String before = s.at(StationMenu.RUNNING);
        s.withServer(() -> s.world.run(100));
        assertTrue(before.contains("station.time"), before);
        assertFalse(before.equals(s.at(StationMenu.RUNNING)), before);
    }

    @Test
    void breakingItClosesTheMenu() {
        Screen s = new Screen();
        Station mill = s.openStation(StationKind.MILL);
        s.withServer(() -> s.world.service.breakAt(mill, true));
        assertNull(s.current());
    }

    @Test
    void walkingAwayClosesOnClick() {
        Screen s = new Screen();
        s.openStation(StationKind.MILL);
        when(s.player.hasPermission("rpgcooking.use")).thenReturn(false);
        s.click(StationMenu.TAKE_ALL);
        assertNull(s.current());
        verify(s.lang).send(any(), eq("station.denied"));
    }
}
