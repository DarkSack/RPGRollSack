package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.storage.MailRow;
import com.sack.rpgroll.traders.storage.TradeStore;
import org.bukkit.inventory.ItemStack;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/** Lo que no se pudo entregar en el momento: ítems y dinero que esperan a su jugador. */
public final class Mailbox {

    private final TradeStore store;
    private CurrencyAdapter currency;
    private final ItemCodec codec;
    private final Clock clock;
    private final Set<UUID> delivering = ConcurrentHashMap.newKeySet();

    public Mailbox(TradeStore store, CurrencyAdapter currency, ItemCodec codec, Clock clock) {
        this.store = store;
        this.currency = currency;
        this.codec = codec;
        this.clock = clock;
    }

    /** La moneda se elige un tick después de arrancar. */
    public void currency(CurrencyAdapter currency) {
        this.currency = currency;
    }

    public void post(UUID player, List<ItemStack> items, String currencyId, double money, String reason) {
        postEncoded(player, codec.encode(items), currencyId, money, reason);
    }

    void postEncoded(UUID player, byte[] items, String currencyId, double money, String reason) {
        store.addMail(new MailRow(0, player, items, currencyId, money, reason, clock.millis()));
    }

    /** Envíos pendientes del jugador; el futuro se completa fuera del hilo principal. */
    public CompletableFuture<List<MailRow>> pending(UUID player) {
        return store.mail(player);
    }

    /** Envíos entregados del todo y envíos que siguen esperando. */
    public record Delivery(int delivered, int left) {
    }

    /**
     * Lee el buzón y, ya en {@code main} (el hilo principal), entrega lo que cabe; lo que no, se queda. Si ya hay una
     * entrega en curso para el jugador no hace nada: dos lecturas de las mismas filas duplicarían los ítems.
     */
    public CompletableFuture<Delivery> deliver(UUID player, TradeInventory inventory, Executor main) {
        if (!delivering.add(player)) {
            return CompletableFuture.completedFuture(new Delivery(0, 0));
        }
        return store.mail(player)
                .thenApplyAsync(rows -> give(player, rows, inventory), main)
                .whenComplete((delivery, error) -> delivering.remove(player));
    }

    private Delivery give(UUID player, List<MailRow> rows, TradeInventory inventory) {
        int left = 0;
        for (MailRow row : rows) {
            List<ItemStack> leftover;
            try {
                leftover = inventory.give(codec.decode(row.items()));
            } catch (RuntimeException e) {
                // El envío se queda entero: mejor repetir el intento que perderlo.
                left++;
                continue;
            }
            store.deleteMail(row.id());
            double money = row.money();
            if (money > 0 && currency.deposit(player, row.currency(), money, false,
                    "traders:mailbox:" + row.id()) == CurrencyResult.SUCCESS) {
                money = 0;
            }
            if (!leftover.isEmpty() || money > 0) {
                post(player, leftover, row.currency(), money, row.reason());
                left++;
            }
        }
        return new Delivery(rows.size() - left, left);
    }
}
