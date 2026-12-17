package com.sack.rpgroll.traders.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.traders.fakes.FakeCurrency;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Recoger el buzón con la base de datos tardando en responder. */
class MailboxTest {

    final MemoryTradeStore store = new MemoryTradeStore();
    final Mailbox mailbox = new Mailbox(store, new FakeCurrency(), FakeItems.codec(), new MutableClock());
    final FakeInventory inv = new FakeInventory();
    final UUID player = UUID.randomUUID();
    /** Lo que espera al siguiente tick. */
    final Queue<Runnable> mainThread = new ArrayDeque<>();

    MailboxTest() {
        mailbox.post(player, List.of(Stacks.plain(Material.EMERALD, 2)), null, 0, "prueba");
    }

    void tick() {
        while (!mainThread.isEmpty()) {
            mainThread.poll().run();
        }
    }

    @Test
    void collectingTwiceBeforeTheDatabaseAnswersGivesOnce() {
        store.reads = new CompletableFuture<>();
        CompletableFuture<Mailbox.Delivery> first = mailbox.deliver(player, inv, mainThread::add);
        CompletableFuture<Mailbox.Delivery> second = mailbox.deliver(player, inv, mainThread::add);
        store.reads.complete(null);
        tick();
        assertEquals(new Mailbox.Delivery(1, 0), first.join());
        assertEquals(new Mailbox.Delivery(0, 0), second.join());
        assertEquals(2, inv.get("emerald"));
    }

    @Test
    void itemsAreGivenOnTheMainThread() {
        CompletableFuture<Mailbox.Delivery> delivery = mailbox.deliver(player, inv, mainThread::add);
        assertFalse(delivery.isDone());
        assertEquals(0, inv.get("emerald"));
        tick();
        assertEquals(2, inv.get("emerald"));
    }

    @Test
    void aFailedReadKeepsTheMailAndAllowsRetrying() {
        store.reads = CompletableFuture.failedFuture(new IllegalStateException("base caída"));
        assertThrows(CompletionException.class, mailbox.deliver(player, inv, Runnable::run)::join);
        store.reads = CompletableFuture.completedFuture(null);
        assertEquals(new Mailbox.Delivery(1, 0), mailbox.deliver(player, inv, Runnable::run).join());
        assertEquals(2, inv.get("emerald"));
    }
}
