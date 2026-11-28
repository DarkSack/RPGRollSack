package com.sack.rpgroll.utilities.math;

/**
 * Aritmética saturada para cantidades {@code long} (energía, saldos, existencias). Nunca desborda: si el resultado
 * exacto no cabe, devuelve {@link Long#MAX_VALUE} o {@link Long#MIN_VALUE} según su signo.
 */
public final class SafeMath {

    private SafeMath() {
    }

    /** Suma saturada: {@code a + b} acotado a {@code [Long.MIN_VALUE, Long.MAX_VALUE]}. */
    public static long add(long a, long b) {
        try {
            return Math.addExact(a, b);
        } catch (ArithmeticException e) {
            // Solo desborda con operandos del mismo signo: el signo del resultado es el de ambos.
            return a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
    }

    /** Resta saturada: {@code a - b} acotado a {@code [Long.MIN_VALUE, Long.MAX_VALUE]}. */
    public static long sub(long a, long b) {
        try {
            return Math.subtractExact(a, b);
        } catch (ArithmeticException e) {
            // Solo desborda con signos distintos: el resultado tiene el signo de a.
            return a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
    }

    /** Multiplicación saturada: {@code a * b} acotado a {@code [Long.MIN_VALUE, Long.MAX_VALUE]}. */
    public static long mul(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException e) {
            // El signo del producto exacto es el producto de los signos.
            return (a < 0) != (b < 0) ? Long.MIN_VALUE : Long.MAX_VALUE;
        }
    }

    /**
     * Limita {@code v} al intervalo entre {@code min} y {@code max}. Si los límites vienen al revés, se ordenan
     * antes de aplicar el límite.
     */
    public static long clamp(long v, long min, long max) {
        long lo = Math.min(min, max);
        long hi = Math.max(min, max);
        return Math.max(lo, Math.min(hi, v));
    }

    /**
     * Cantidad transferible: {@code min(available, room, limit)}, nunca negativa. Un operando negativo cuenta como 0.
     */
    public static long transfer(long available, long room, long limit) {
        return Math.min(Math.max(0, available), Math.min(Math.max(0, room), Math.max(0, limit)));
    }
}
