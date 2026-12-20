package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.storage.MailRow;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Con los repartos de un contrato; los de un intercambio están en TradeTransactionServiceTest. */
class ExchangeTest {

    final Shop shop = new Shop();
    final FakeCurrency money = new FakeCurrency();
    final Exchange exchange = shop.transactions(money, 0).exchange();
    final UUID player = new UUID(0, 1);
    final FakeInventory inv = new FakeInventory();
    int taken;

    TradeOutcome run(Map<ItemRef, Integer> costs, List<ItemStack> results, double price) {
        return exchange.run(new Exchange.Deal(player, "board:campo", "saco_trigo_32", costs, results, null, price), inv,
                () -> taken++);
    }

    JournalRow row() {
        return shop.store.journal.values().iterator().next();
    }

    @Test
    void paysWithoutTakingAnything() {
        assertEquals(TradeOutcome.SUCCESS, run(Map.of(), List.of(), -30));
        assertEquals(30, money.of(player));
        assertEquals(JournalState.COMMITTED, row().state());
        assertEquals(-30, row().money());
        assertEquals("board:campo", row().trader());
        assertEquals(1, taken);
    }

    @Test
    void chargesWithoutItems() {
        money.balance.put(player, 80.0);
        assertEquals(TradeOutcome.SUCCESS, run(Map.of(), List.of(), 50));
        assertEquals(30, money.of(player));
        assertEquals(50, row().money());
    }

    @Test
    void withoutEconomyTheItemsComeBack() {
        inv.with("wheat", 40);
        money.forced = CurrencyResult.UNAVAILABLE;
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, run(Map.of(ItemRef.parse("wheat"), 32), List.of(), -30));
        assertEquals(40, inv.get("wheat"));
        assertEquals(JournalState.ROLLED_BACK, row().state());
        assertEquals(0, taken);
    }

    @Test
    void whatDoesNotFitGoesToTheMailbox() {
        inv.full = true;
        assertEquals(TradeOutcome.MAILED, run(Map.of(), List.of(Stacks.plain(Material.EMERALD, 2)), -30));
        assertEquals(30, money.of(player));
        MailRow mail = shop.store.mail.values().iterator().next();
        assertEquals("EMERALDx2", FakeItems.describe(FakeItems.codec().decode(mail.items())));
        assertEquals(0, mail.money());
        assertEquals(JournalState.MAILED, row().state());
        assertEquals(1, taken);
    }
}
