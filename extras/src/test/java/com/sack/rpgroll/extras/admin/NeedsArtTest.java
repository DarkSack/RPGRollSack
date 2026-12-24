package com.sack.rpgroll.extras.admin;

import com.sack.rpgroll.extras.MenuArt;
import com.sack.rpgroll.extras.admin.NeedsAdminMenu.View;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.stream.IntStream;

/** Las casillas de cada vista del panel son las de su dibujo. */
class NeedsArtTest {

    private static final int BACK = NeedsAdminMenu.BACK;
    private static final int CLOSE = NeedsAdminMenu.CLOSE;

    @Test
    void everyViewDrawsItsButtons() throws IOException {
        plates(View.HOME, IntStream.concat(IntStream.of(NeedsAdminMenu.HOME_STATS), IntStream.of(4, 29, 31, 33, 40, CLOSE))
                .toArray());
        plates(View.STAT, 4, 20, 22, 24, BACK, CLOSE);
        plates(View.AFK, 4, 20, 24, BACK, CLOSE);
        plates(View.WORLDS, 4, BACK, CLOSE);
        plates(View.PLAYERS, 4, BACK, CLOSE);
        plates(View.PLAYER, BACK, 47, 49, 51, CLOSE);
    }

    @Test
    void theListsHaveHolesForTheirItems() throws IOException {
        for (View list : new View[] {View.WORLDS, View.PLAYERS}) {
            MenuArt.assertHoles(list.id, NeedsAdminMenu.SIZE, MenuArt.CAMP, NeedsAdminMenu.LIST_FIRST, NeedsAdminMenu.LIST_LAST);
        }
        for (int row = 0; row < NeedsAdminMenu.PLAYER_ROWS; row++) {
            for (int slot : new int[] {row * 9, row * 9 + 8}) {
                MenuArt.assertHoles(View.PLAYER.id, NeedsAdminMenu.SIZE, MenuArt.CAMP, slot, slot);
            }
        }
    }

    private static void plates(View view, int... slots) throws IOException {
        MenuArt.assertPlates(view.id, NeedsAdminMenu.SIZE, slots);
    }
}
