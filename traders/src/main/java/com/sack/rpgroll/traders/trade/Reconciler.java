package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.storage.TradeStore;

import java.time.Clock;

/**
 * Al arrancar cierra lo que quedó a medias: TAKEN (cobrado, sin entregar) manda los resultados al buzón; PENDING
 * (sin cobrar) se da por abandonado. El dinero ya quedó cobrado o pagado antes de TAKEN, así que solo viajan ítems.
 */
public final class Reconciler {

    private final TradeStore store;
    private final Mailbox mailbox;
    private final Clock clock;

    public Reconciler(TradeStore store, Mailbox mailbox, Clock clock) {
        this.store = store;
        this.mailbox = mailbox;
        this.clock = clock;
    }

    /** @return filas cerradas */
    public int reconcile() {
        int n = 0;
        for (JournalRow row : store.openJournal()) {
            if (row.state() == JournalState.TAKEN) {
                mailbox.postEncoded(row.player(), row.results(), null, 0, "reinicio a mitad del intercambio " + row.tx());
                store.saveJournal(row.withState(JournalState.MAILED, clock.millis()));
            } else {
                store.saveJournal(row.withState(JournalState.ABANDONED, clock.millis()));
            }
            n++;
        }
        return n;
    }
}
