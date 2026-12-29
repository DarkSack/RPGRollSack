package com.sack.rpgroll.cooking.item;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Cómo va un banquete.
 *
 * @param portions las que tenía entero
 * @param left     las que quedan
 * @param guests   quién tomó ya la suya
 */
public record Feast(int portions, int left, Set<UUID> guests) {

    /** Cómo se ve: cada una es un modelo, {@code served/<id>} más su sufijo. */
    public enum Stage {
        FULL(""), HALF("_half"), CRUMBS("_crumbs");

        public final String suffix;

        Stage(String suffix) {
            this.suffix = suffix;
        }
    }

    public Feast {
        guests = Set.copyOf(guests);
    }

    public boolean started() {
        return left < portions || !guests.isEmpty();
    }

    /** Con una porción menos, la de ese invitado. */
    public Feast serve(UUID guest) {
        Set<UUID> now = new LinkedHashSet<>(guests);
        now.add(guest);
        return new Feast(portions, left - 1, now);
    }

    public Stage stage() {
        return left * 3 > portions * 2 ? Stage.FULL : left * 3 > portions ? Stage.HALF : Stage.CRUMBS;
    }
}
