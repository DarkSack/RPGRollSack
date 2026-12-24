package com.sack.rpgroll.cooking.nutrition;

import java.util.Arrays;

/** Una cantidad de cada nutriente. No cambia: cada operación da otra. */
public final class Nutrients {

    public static final Nutrients ZERO = new Nutrients(new double[Nutrient.values().length]);
    private static final double MAX = 100;

    private final double[] amounts;

    private Nutrients(double[] amounts) {
        this.amounts = amounts;
    }

    /** @param each lo mismo en todos */
    public static Nutrients all(double each) {
        double[] out = new double[Nutrient.values().length];
        Arrays.fill(out, each);
        return new Nutrients(out);
    }

    public double get(Nutrient n) {
        return amounts[n.ordinal()];
    }

    public Nutrients with(Nutrient n, double amount) {
        double[] out = amounts.clone();
        out[n.ordinal()] = amount;
        return new Nutrients(out);
    }

    public Nutrients plus(Nutrients other) {
        return plus(other, 1);
    }

    public Nutrients plus(Nutrients other, double times) {
        double[] out = amounts.clone();
        for (int i = 0; i < out.length; i++) {
            out[i] += other.amounts[i] * times;
        }
        return new Nutrients(out);
    }

    public Nutrients times(double factor) {
        return ZERO.plus(this, factor);
    }

    /** Como barras: de 0 a 100. */
    public Nutrients clamped() {
        double[] out = amounts.clone();
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.clamp(out[i], 0, MAX);
        }
        return new Nutrients(out);
    }

    /** Suma de los cinco de comida. */
    public double food() {
        return Nutrient.FOOD.stream().mapToDouble(this::get).sum();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Nutrients n && Arrays.equals(amounts, n.amounts);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(amounts);
    }

    @Override
    public String toString() {
        return Arrays.toString(amounts);
    }
}
