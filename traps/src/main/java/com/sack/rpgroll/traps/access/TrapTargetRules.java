package com.sack.rpgroll.traps.access;

/** Quién recibe una trampa con dueño. Función pura, sin Bukkit, para poder probarla sin servidor. */
public final class TrapTargetRules {

    private TrapTargetRules() {
    }

    /** Lo que se sabe de la víctima candidata. */
    public record TargetFacts(boolean player, boolean hostile, boolean creativeOrSpectator,
                              boolean ally, boolean worldPvp) {
    }

    public static boolean affects(boolean owned, TargetFacts t, boolean harmful, boolean mobsTrigger) {
        if (!owned) {
            return true;
        }

        if (t.ally() || t.creativeOrSpectator()) {
            return false;
        }

        if (t.player()) {
            // El PvP se mira por acción: solo las dañinas respetan el mundo sin PvP.
            return !harmful || t.worldPvp();
        }

        return t.hostile() && mobsTrigger;
    }
}
