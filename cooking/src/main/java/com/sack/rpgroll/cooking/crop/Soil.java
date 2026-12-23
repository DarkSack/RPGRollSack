package com.sack.rpgroll.cooking.crop;

/**
 * La tierra bajo un cultivo.
 *
 * @param fertility de 0 a 100
 * @param last      lo último que se cosechó aquí, o null
 */
public record Soil(int fertility, String last) {

    public enum Level { POOR, NORMAL, RICH, EXCELLENT }

    /** La de siempre: no hace falta guardarla. */
    public static final Soil FRESH = new Soil(50, null);
    private static final int COST = 8;
    private static final int ROTATED_COST = 3;
    private static final int COMPOST = 25;

    public Level level() {
        return fertility < 25 ? Level.POOR : fertility < 60 ? Level.NORMAL : fertility < 85 ? Level.RICH : Level.EXCELLENT;
    }

    public Soil harvested(String crop) {
        int cost = last == null || last.equals(crop) ? COST : ROTATED_COST;
        return new Soil(Math.max(0, fertility - cost), crop);
    }

    public Soil composted() {
        return new Soil(Math.min(100, fertility + COMPOST), last);
    }
}
