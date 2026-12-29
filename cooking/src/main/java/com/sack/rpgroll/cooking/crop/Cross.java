package com.sack.rpgroll.cooking.crop;

/**
 * Dos cultivos que juntos pueden dar la semilla de otro.
 *
 * @param chance de 0 a 1, en cada cosecha
 */
public record Cross(String a, String b, String gives, double chance) {

    public boolean of(String one, String other) {
        return a.equals(one) && b.equals(other) || a.equals(other) && b.equals(one);
    }
}
