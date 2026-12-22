package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.storage.TradeStore;
import org.bukkit.inventory.ItemStack;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los pasos 3 a 5 de §5 de la spec, los mismos para intercambios y contratos: diario PENDING → cobrar ítems y dinero →
 * TAKEN → entregar → COMMITTED. Si el dinero falla se devuelven los ítems (ROLLED_BACK); si la entrega falla, el
 * resultado va al buzón (MAILED). Quien llama ya comprobó ítems, saldo y sitio.
 */
public final class Exchange {

    private static final Logger LOG = Logger.getLogger("RPGRoll-Traders");

    /** @param money lo que paga el jugador; negativo, lo que recibe. 0 = no se llama a la moneda (Economy rechaza mover 0)
     *  @param times cuántas veces el intercambio; costes, resultados y dinero ya son del total */
    public record Deal(UUID player, String trader, String trade, Map<ItemRef, Integer> costs, List<ItemStack> results,
                       String currency, double money, int times) {

        /** De una sola vez: contratos y sorteos. */
        public Deal(UUID player, String trader, String trade, Map<ItemRef, Integer> costs, List<ItemStack> results,
                    String currency, double money) {
            this(player, trader, trade, costs, results, currency, money, 1);
        }
    }

    private final TradeStore store;
    private final Mailbox mailbox;
    private CurrencyAdapter currency;
    private final ItemCodec codec;
    private final Clock clock;

    Exchange(TradeStore store, Mailbox mailbox, CurrencyAdapter currency, ItemCodec codec, Clock clock) {
        this.store = store;
        this.mailbox = mailbox;
        this.currency = currency;
        this.codec = codec;
        this.clock = clock;
    }

    void currency(CurrencyAdapter currency) {
        this.currency = currency;
    }

    /**
     * @param onTaken corre una vez, con lo cobrado ya cobrado y antes de entregar
     * @return SUCCESS, MAILED, INSUFFICIENT_FUNDS, ECONOMY_UNAVAILABLE o DISABLED
     */
    public TradeOutcome run(Deal deal, TradeInventory inv, Runnable onTaken) {
        UUID player = deal.player();

        // 3. Diario.
        UUID tx = UUID.randomUUID();
        long now = clock.millis();
        String description = "traders:" + deal.trader() + ":" + deal.trade() + ":" + tx;
        JournalRow row = new JournalRow(tx, player, deal.trader(), deal.trade(), JournalState.PENDING, new byte[0],
                codec.encode(deal.results()), deal.currency(), deal.money(), deal.times(), now, now);
        store.saveJournal(row);

        // 4. Cobrar: primero los ítems (apuntando las pilas exactas), luego el dinero.
        List<ItemStack> taken = new ArrayList<>();
        try {
            for (Map.Entry<ItemRef, Integer> c : deal.costs().entrySet()) {
                taken.addAll(inv.take(c.getKey(), c.getValue()));
            }
            row = row.withTaken(codec.encode(taken), clock.millis());
            if (deal.money() != 0) {
                CurrencyResult paid = deal.money() > 0
                        ? currency.withdraw(player, deal.currency(), deal.money(), true, description)
                        : currency.deposit(player, deal.currency(), -deal.money(), false, description);
                if (paid != CurrencyResult.SUCCESS) {
                    giveBack(player, inv, taken, "devolución: falló el cobro de " + tx);
                    store.saveJournal(row.withState(JournalState.ROLLED_BACK, clock.millis()));
                    return unpaid(paid);
                }
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Fallo al cobrar el intercambio " + tx + "; se devuelve lo quitado", e);
            giveBack(player, inv, taken, "devolución: error al cobrar " + tx);
            store.saveJournal(row.withState(JournalState.ROLLED_BACK, clock.millis()));
            return TradeOutcome.DISABLED;
        }
        row = row.withState(JournalState.TAKEN, clock.millis());
        store.saveJournal(row);

        // 5. Entregar y descontar usos.
        onTaken.run();
        List<ItemStack> leftover;
        try {
            leftover = inv.give(deal.results());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Fallo al entregar el intercambio " + tx + "; va al buzón", e);
            leftover = deal.results();
        }
        if (!leftover.isEmpty()) {
            mailbox.post(player, leftover, null, 0, "entrega pendiente de " + tx);
            store.saveJournal(row.withState(JournalState.MAILED, clock.millis()));
            return TradeOutcome.MAILED;
        }
        store.saveJournal(row.withState(JournalState.COMMITTED, clock.millis()));
        return TradeOutcome.SUCCESS;
    }

    /**
     * Paga algo ya ganado, sin cobrar nada: lo que no salga ahora (no cabe, o la economía no responde) va al buzón.
     *
     * @return si hubo que usar el buzón
     */
    public boolean pay(Deal deal, TradeInventory inv, String what) {
        TradeOutcome outcome = run(deal, inv, () -> { });
        if (outcome != TradeOutcome.SUCCESS && outcome != TradeOutcome.MAILED) {
            mailbox.post(deal.player(), deal.results(), deal.currency(), -deal.money(), what);
        }
        return outcome != TradeOutcome.SUCCESS;
    }

    static TradeOutcome unpaid(CurrencyResult why) {
        return why == CurrencyResult.INSUFFICIENT_FUNDS
                ? TradeOutcome.INSUFFICIENT_FUNDS : TradeOutcome.ECONOMY_UNAVAILABLE;
    }

    /** Devuelve lo quitado; lo que no quepa (o si devolver falla) va al buzón. */
    private void giveBack(UUID player, TradeInventory inv, List<ItemStack> taken, String reason) {
        if (taken.isEmpty()) {
            return;
        }
        List<ItemStack> leftover;
        try {
            leftover = inv.give(taken);
        } catch (RuntimeException e) {
            leftover = taken;
        }
        if (!leftover.isEmpty()) {
            mailbox.post(player, leftover, null, 0, reason);
        }
    }
}
