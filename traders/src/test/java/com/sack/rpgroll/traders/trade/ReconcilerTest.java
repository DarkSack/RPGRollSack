package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

class ReconcilerTest {

    final MutableClock clock = new MutableClock();
    final MemoryTradeStore store = new MemoryTradeStore();
    final Mailbox mailbox = new Mailbox(store, new FakeCurrency(), FakeItems.codec(), clock);
    final Reconciler reconciler = new Reconciler(store, mailbox, clock);
    final UUID player = UUID.randomUUID();

    JournalRow row(JournalState state) {
        byte[] results = FakeItems.codec().encode(List.of(Stacks.plain(Material.EMERALD, 2)));
        return new JournalRow(UUID.randomUUID(), player, "cave_goblin", "cave_goblin_iron", state, new byte[0],
                results, null, 0, 1, 1);
    }

    @Test
    void takenRowGoesToMailboxOnce() {
        JournalRow taken = row(JournalState.TAKEN);
        store.saveJournal(taken);
        assertEquals(1, reconciler.reconcile());
        assertEquals(0, reconciler.reconcile());
        assertEquals(1, store.mail(player).join().size());
        assertEquals("EMERALDx2", FakeItems.describe(FakeItems.codec().decode(store.mail(player).join().get(0).items())));
        assertEquals(JournalState.MAILED, store.journal(taken.tx()).join().orElseThrow().state());
    }

    @Test
    void pendingRowIsAbandoned() {
        JournalRow pending = row(JournalState.PENDING);
        store.saveJournal(pending);
        assertEquals(1, reconciler.reconcile());
        assertEquals(JournalState.ABANDONED, store.journal(pending.tx()).join().orElseThrow().state());
        assertEquals(0, store.mail(player).join().size());
    }
}
