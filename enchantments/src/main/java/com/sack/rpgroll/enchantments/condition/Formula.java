package com.sack.rpgroll.enchantments.condition;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * Cuentas de los YAML: {@code 2 + {level} * 1.5}, {@code min(20, target.maxhealth * 0.05)}.
 * Operadores {@code + - * / % ^} y paréntesis; funciones min, max, floor, ceil, round, abs, sqrt y
 * rand(a, b). Los nombres (con o sin llaves) los resuelve quien llama. Devuelve NaN si la cuenta está
 * mal escrita o usa un nombre que no existe.
 */
public final class Formula {

    private final String text;
    private final Function<String, Double> variables;
    private int pos;

    private Formula(String text, Function<String, Double> variables) {
        this.text = text;
        this.variables = variables;
    }

    public static double eval(String raw, Function<String, Double> variables) {

        if (raw == null) {
            return Double.NaN;
        }

        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            // No es un número suelto: se calcula.
        }

        Formula formula = new Formula(raw, variables);

        try {
            double value = formula.sum();
            formula.skipSpaces();
            return formula.pos == raw.length() ? value : Double.NaN;
        } catch (IllegalArgumentException e) {
            return Double.NaN;
        }
    }

    private double sum() {
        double value = product();
        while (true) {
            if (take('+')) {
                value += product();
            } else if (take('-')) {
                value -= product();
            } else {
                return value;
            }
        }
    }

    private double product() {
        double value = unary();
        while (true) {
            if (take('*')) {
                value *= unary();
            } else if (take('/')) {
                double by = unary();
                value = by == 0 ? 0 : value / by;
            } else if (take('%')) {
                double by = unary();
                value = by == 0 ? 0 : value % by;
            } else {
                return value;
            }
        }
    }

    private double unary() {
        if (take('-')) {
            return -unary();
        }
        double base = atom();
        return take('^') ? Math.pow(base, unary()) : base;
    }

    private double atom() {

        if (take('(')) {
            double value = sum();
            expect(')');
            return value;
        }

        if (take('{')) {
            int end = text.indexOf('}', pos);
            if (end < 0) {
                throw new IllegalArgumentException("falta }");
            }
            String name = text.substring(pos, end).trim();
            pos = end + 1;
            return variable(name);
        }

        int start = pos;

        while (pos < text.length() && (Character.isLetterOrDigit(text.charAt(pos)) || text.charAt(pos) == '.'
                || text.charAt(pos) == '_')) {
            pos++;
        }

        if (start == pos) {
            throw new IllegalArgumentException("se esperaba un valor");
        }

        String word = text.substring(start, pos);

        if (Character.isDigit(word.charAt(0)) || word.charAt(0) == '.') {
            return Double.parseDouble(word);
        }

        return take('(') ? function(word.toLowerCase(Locale.ROOT)) : variable(word);
    }

    private double function(String name) {

        double a = sum();
        double b = Double.NaN;

        if (take(',')) {
            b = sum();
        }

        expect(')');

        return switch (name) {
            case "min" -> Math.min(a, b);
            case "max" -> Math.max(a, b);
            case "floor" -> Math.floor(a);
            case "ceil" -> Math.ceil(a);
            case "round" -> Math.round(a);
            case "abs" -> Math.abs(a);
            case "sqrt" -> Math.sqrt(Math.max(0, a));
            case "rand" -> a + ThreadLocalRandom.current().nextDouble() * (b - a);
            default -> throw new IllegalArgumentException("función desconocida: " + name);
        };
    }

    private double variable(String name) {
        Double value = variables.apply(name);
        return value == null ? Double.NaN : value;
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
    }

    private boolean take(char c) {
        skipSpaces();
        if (pos < text.length() && text.charAt(pos) == c) {
            pos++;
            skipSpaces();
            return true;
        }
        return false;
    }

    private void expect(char c) {
        if (!take(c)) {
            throw new IllegalArgumentException("se esperaba " + c);
        }
    }

}
