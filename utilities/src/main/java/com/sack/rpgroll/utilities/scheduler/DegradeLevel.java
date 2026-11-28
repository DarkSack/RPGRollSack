package com.sack.rpgroll.utilities.scheduler;

/** Cuánto se recorta el trabajo según el MSPT medio del servidor. */
public enum DegradeLevel {
    NORMAL, REDUCED_FX, SLOW, PAUSE;

    /** Umbrales de MSPT (performance.yml: degrade.*). */
    public record Thresholds(double reducedFx, double slow, double pause) {
        public static final Thresholds DEFAULTS = new Thresholds(40, 45, 48);

        public DegradeLevel levelFor(double mspt) {
            if (mspt >= pause) return PAUSE;
            if (mspt >= slow) return SLOW;
            if (mspt >= reducedFx) return REDUCED_FX;
            return NORMAL;
        }
    }
}
