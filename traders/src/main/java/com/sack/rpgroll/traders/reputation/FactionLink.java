package com.sack.rpgroll.traders.reputation;

import java.util.UUID;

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

    boolean exists(String faction);

    void add(UUID player, String faction, int points);
}
