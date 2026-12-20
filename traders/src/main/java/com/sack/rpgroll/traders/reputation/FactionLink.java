package com.sack.rpgroll.traders.reputation;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Las facciones de RPGRoll-Ascension. */
public interface FactionLink {

    /** Sin Ascension. */
    FactionLink NONE = new FactionLink() {
        @Override
        public boolean exists(String faction) {
            return false;
        }

        @Override
        public void add(UUID player, String faction, int points) {
        }
    };

    /** Con un Ascension de otra versión, sin enlace: no puede dejar a Traders a medio arrancar. */
    static FactionLink orNone(Supplier<FactionLink> source, Consumer<String> warn) {
        try {
            return source.get();
        } catch (RuntimeException | LinkageError e) {
            warn.accept("✘ No se pudo enlazar con RPGRoll-Ascension; las facciones usan su propio descuento: " + e);
            return NONE;
        }
    }

    boolean exists(String faction);

    void add(UUID player, String faction, int points);
}
