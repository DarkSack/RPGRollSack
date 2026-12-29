package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.store.DrawerClicks.Did;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DrawerClicksTest extends StoreFixture {
    private long now = 1000;
    private final PlayerSaves saves = new PlayerSaves(() -> { }, mock(AuditLog.class), stacks::kind);
    private final DrawerClicks clicks = new DrawerClicks(stacks, () -> now, saves);
    private final DrawerType type = single();
    private final Device d = drawer(type);

    @Test void rightClickStoresTheHand() {
        mine[0] = of("STONE", 40);
        mine[5] = of("STONE", 10);
        assertEquals(Did.PUT, clicks.right(player, d, 0));
        assertEquals(40, d.bins.amount(0));
        assertEquals(10, has("STONE"));
        assertTrue(touched.contains(d));
        assertFalse(saves.saved(player));
    }

    @Test void aSecondRightClickSoonStoresEverythingAlike() {
        mine[0] = of("STONE", 40);
        mine[5] = of("STONE", 10);
        mine[7] = of("STONE#name", 3);
        mine[9] = of("DIRT", 8);
        clicks.right(player, d, 0);
        now += 10;
        assertEquals(Did.PUT_ALL, clicks.right(player, d, 0));
        assertEquals(50, d.bins.amount(0));
        assertEquals(3, has("STONE#name"));
        assertEquals(8, has("DIRT"));
    }

    @Test void aLateSecondClickDoesNothing() {
        mine[0] = of("STONE", 40);
        mine[5] = of("STONE", 10);
        clicks.right(player, d, 0);
        now += 11;
        assertEquals(Did.NOTHING, clicks.right(player, d, 0));
        assertEquals(10, has("STONE"));
    }

    @Test void theLastDrawerIsRememberedAsLongAsADoubleClick() {
        assertTrue(clicks.recent(player).isEmpty());
        mine[0] = of("STONE", 40);
        clicks.right(player, d, 0);
        now += 10;
        assertEquals(d.id, clicks.recent(player).orElseThrow());
        now++;
        assertTrue(clicks.recent(player).isEmpty());
    }

    @Test void aDoubleClickIsForOneDrawerOnly() {
        Device other = drawer(type);
        mine[0] = of("STONE", 40);
        mine[5] = of("STONE", 10);
        clicks.right(player, d, 0);
        assertEquals(Did.NOTHING, clicks.right(player, other, 0));
        assertEquals(0, other.bins.amount(0));
    }

    @Test void leftClickTakesAStackAndSneakingOne() {
        stacks.max = k -> k.equals("ENDER_PEARL") ? 16 : 64;
        d.bins.add(0, of("ENDER_PEARL", 1), 100, false);
        assertEquals(Did.TOOK, clicks.left(player, d, 0));
        assertEquals(16, has("ENDER_PEARL"));
        when(player.isSneaking()).thenReturn(true);
        clicks.left(player, d, 0);
        assertEquals(17, has("ENDER_PEARL"));
        assertEquals(83, d.bins.amount(0));
    }

    @Test void onlyWhatFitsComesOut() {
        Arrays.fill(mine, of("DIRT", 64));
        mine[3] = of("STONE", 60);
        d.bins.add(0, of("STONE", 1), 100, false);
        assertEquals(Did.TOOK, clicks.left(player, d, 0));
        assertEquals(64, has("STONE"));
        assertEquals(96, d.bins.amount(0));
        assertEquals(Did.POCKETS_FULL, clicks.left(player, d, 0));
        assertEquals(96, d.bins.amount(0));
    }

    @Test void anotherItemStaysInTheHand() {
        d.bins.add(0, of("STONE", 1), 5, false);
        for (String kind : new String[]{"DIRT", "STONE#name"}) {
            mine[0] = of(kind, 9);
            assertEquals(Did.OTHER_ITEM, clicks.right(player, d, 0));
            assertEquals(9, has(kind));
        }
        assertEquals(5, d.bins.amount(0));
    }

    @Test void whatDoesNotStackIsRefused() {
        stacks.max = k -> k.endsWith("SHULKER_BOX") || k.endsWith("SWORD") ? 1 : 64;
        for (String kind : new String[]{"IRON_SWORD", "SHULKER_BOX"}) {
            mine[0] = of(kind, 1);
            assertEquals(Did.NO_STACK, clicks.right(player, d, 0));
            assertEquals(1, has(kind));
        }
    }

    @Test void aFullDrawerKeepsTheRestInTheHandEvenIfItDiscards() {
        DrawerType.toggleVoids(d);
        d.bins.add(0, of("STONE", 1), 2040, false);
        mine[0] = of("STONE", 40);
        assertEquals(Did.PUT, clicks.right(player, d, 0));
        assertEquals(32, has("STONE"));
        now += 100;
        assertEquals(Did.FULL, clicks.right(player, d, 0));
        assertEquals(32, has("STONE"));
        assertEquals(2048, d.bins.amount(0));
    }

    @Test void anEmptyHandSneakingOpensTheMenu() {
        when(player.isSneaking()).thenReturn(true);
        assertEquals(Did.MENU, clicks.right(player, d, 0));
    }

    @Test void anEmptiedDrawerIsFreeUnlessLocked() {
        d.bins.add(0, of("STONE", 1), 1, false);
        clicks.left(player, d, 0);
        mine[0] = of("DIRT", 4);
        assertEquals(Did.PUT, clicks.right(player, d, 0));

        Device locked = drawer(type);
        DrawerType.toggleLocked(locked);
        locked.bins.add(0, of("STONE", 1), 1, false);
        mine[0] = null;
        clicks.left(player, locked, 0);
        mine[0] = of("DIRT", 4);
        assertEquals(Did.OTHER_ITEM, clicks.right(player, locked, 0));
        DrawerType.toggleLocked(locked); // al soltarlo queda libre
        assertEquals(Did.PUT, clicks.right(player, locked, 0));
    }

    @Test void aBusyDrawerDoesNothing() {
        d.bins.add(0, of("STONE", 1), 5, false);
        d.busy = true;
        assertEquals(Did.NOTHING, clicks.left(player, d, 0));
        mine[0] = of("STONE", 4);
        assertEquals(Did.NOTHING, clicks.right(player, d, 0));
        assertEquals(5, d.bins.amount(0));
    }

    @Test void eachQuarterOfTheFrontIsItsOwnFromEverySide() {
        DrawerType four = type("{type: drawer, tier: 2, bins: 4, capacity: 1024}");
        // Norte, sur, este y oeste: arriba a la izquierda de quien lo mira
        Vector[] left = {new Vector(0.9, 0.9, 0), new Vector(0.1, 0.9, 1), new Vector(1, 0.9, 0.9), new Vector(0, 0.9, 0.1)};
        for (int face = 0; face < 4; face++) {
            Vector v = left[face];
            assertEquals(0, DrawerClicks.bin(four, face, v), "cara " + face);
            assertEquals(2, DrawerClicks.bin(four, face, v.clone().setY(0.1)), "cara " + face);
            Vector right = face < 2 ? v.clone().setX(1 - v.getX()) : v.clone().setZ(1 - v.getZ());
            assertEquals(1, DrawerClicks.bin(four, face, right), "cara " + face);
            assertEquals(3, DrawerClicks.bin(four, face, right.clone().setY(0.1)), "cara " + face);
        }
        assertEquals(0, DrawerClicks.bin(type, 0, new Vector(0.9, 0.1, 0)));
    }

    @Test void inADrawerOfFourAnItemKeepsItsPlace() {
        DrawerType four = type("{type: drawer, tier: 2, bins: 4, capacity: 1024}");
        Device q = drawer(four);
        mine[0] = of("STONE", 10);
        clicks.right(player, q, 2);
        now += 100;
        mine[0] = of("STONE", 10);
        clicks.right(player, q, 1);
        assertEquals(20, q.bins.amount(2));
        assertEquals(0, q.bins.amount(1));
        now += 100;
        mine[0] = of("DIRT", 10);
        assertEquals(Did.OTHER_ITEM, clicks.right(player, q, 2));
        assertEquals(Did.PUT, clicks.right(player, q, 3));
    }

    @Test void theCompactorHasTheBiggestAboveAndTheOthersBelow() {
        Compacting forms = new Compacting(() -> java.util.List.of(new Compacting.Pair(of("NUGGET", 1), of("INGOT", 1), 9),
                new Compacting.Pair(of("INGOT", 1), of("BLOCK", 1), 9)), stacks);
        DrawerType c = type("{type: drawer, tier: 3, compacting: true, capacity: 1024}", forms);
        assertEquals(0, DrawerClicks.bin(c, 1, new Vector(0.1, 0.9, 1)));
        assertEquals(0, DrawerClicks.bin(c, 1, new Vector(0.9, 0.9, 1)));
        assertEquals(1, DrawerClicks.bin(c, 1, new Vector(0.1, 0.1, 1)));
        assertEquals(2, DrawerClicks.bin(c, 1, new Vector(0.9, 0.1, 1)));
        Device q = drawer(c);
        mine[0] = of("STONE", 5);
        assertEquals(Did.NO_FORMS, clicks.right(player, q, 0));
        mine[0] = of("INGOT", 20);
        assertEquals(Did.PUT, clicks.right(player, q, 2), "en cualquier sitio del frente");
        clicks.left(player, q, 0);
        assertEquals(java.util.List.of(2, 0), java.util.List.of(has("BLOCK"), has("INGOT")));
        clicks.left(player, q, 2);
        assertEquals(18, has("NUGGET"));
        assertTrue(q.bins.free(0));
    }
}
