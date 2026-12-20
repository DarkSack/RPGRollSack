package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

/** El buzón dice lo que trae cada envío antes de recogerlo. */
class MailboxMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    void post(double money, ItemStack... items) {
        screen.services.mailbox().post(Screen.ANA, List.of(items), null, money, "farmer");
    }

    void open() {
        screen.open(() -> new MailboxMenu(screen.player, screen.services));
    }

    @Test
    void anEntryListsWhatItBrings() {
        post(12, Stacks.plain(Material.BREAD, 16), Stacks.plain(Material.WHEAT, 3), Stacks.plain(Material.EMERALD, 1));
        open();
        assertShows(screen.at(0), "BREAD", "mailbox.entry [reason, farmer]", "shop.line [amount, 16, item, ",
                "shop.line [amount, 3, item, ", "shop.line [amount, 1, item, ", "mailbox.money [money, 12.0$]");
    }

    @Test
    void aLongOneIsCut() {
        post(0, Stream.generate(() -> Stacks.plain(Material.BREAD, 5)).limit(11).toArray(ItemStack[]::new));
        open();
        assertEquals(8, screen.at(0).split("shop.line", -1).length - 1);
        assertShows(screen.at(0), "mailbox.more [count, 3]");
    }

    @Test
    void onlyMoneyKeepsTheChest() {
        post(12);
        open();
        assertTrue(screen.at(0).startsWith("CHEST mailbox.entry"), screen.at(0));
    }
}
