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
import java.util.UUID;

/** Lo que no se pudo entregar en el momento: ítems y dinero que esperan a su jugador. */
public final class Mailbox {

    private final TradeStore store;
    private CurrencyAdapter currency;
    private final ItemCodec codec;
    private final Clock clock;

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

    /** Envíos pendientes del jugador (lectura que espera a la base de datos). */
    public List<MailRow> pending(UUID player) {
        return store.mail(player);
    }

    /**
     * Entrega lo que cabe; lo que no, se queda en el buzón.
     *
     * @return cuántos envíos siguen pendientes
     */
    // shortcut: lee la base en el hilo principal (al entrar y desde el menú); pasar a asíncrono si pesa con MySQL.
    public int deliver(UUID player, TradeInventory inventory) {
        int left = 0;
        for (MailRow row : store.mail(player)) {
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
        return left;
    }
}
