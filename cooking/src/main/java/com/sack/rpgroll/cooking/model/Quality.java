package com.sack.rpgroll.cooking.model;

/** Lo bien que ha salido algo. La de siempre es Común, y no se escribe en el ítem. */
public enum Quality {
    COMMON(0, 20, 1), GOOD(30, 45, 1.1), EXCELLENT(55, 65, 1.25), GOURMET(75, 85, 1.4), LEGENDARY(92, 100, 1.6);

    /** Los puntos, de 0 a 100, con los que se llega. */
    public final int from;
    /** Los puntos que vale como ingrediente. */
    public final int worth;
    /** Lo que multiplica lo que alimenta, lo que dura su efecto y su precio. */
    public final double factor;

    Quality(int from, int worth, double factor) {
        this.from = from;
        this.worth = worth;
        this.factor = factor;
    }

    public static Quality of(double points) {
        Quality out = COMMON;
        for (Quality quality : values()) {
            if (points >= quality.from) {
                out = quality;
            }
        }
        return out;
    }

    /** La de esa posición; fuera de la escala, la más cercana. */
    public static Quality at(int position) {
        return values()[Math.clamp(position, 0, values().length - 1)];
    }
}
