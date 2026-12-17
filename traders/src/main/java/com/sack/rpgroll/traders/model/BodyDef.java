package com.sack.rpgroll.traders.model;

import java.util.Locale;

/** Cuerpo de un comerciante: {@code tipo:valor}, o {@code wandering} a secas. */
public record BodyDef(Kind kind, String value) {

    public enum Kind { MOBS, SKIN, VILLAGER, WANDERING, NPC }

    /** El de último recurso: un aldeano sin oficio. */
    public static final BodyDef PLAIN = new BodyDef(Kind.VILLAGER, "none");

    public static BodyDef parse(String raw) {
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.equals("wandering")) {
            return new BodyDef(Kind.WANDERING, "");
        }
        int colon = s.indexOf(':');
        String value = s.substring(colon + 1);
        if (colon > 0 && !value.isBlank()) {
            for (Kind k : Kind.values()) {
                if (k != Kind.WANDERING && k.name().toLowerCase(Locale.ROOT).equals(s.substring(0, colon))) {
                    return new BodyDef(k, value);
                }
            }
        }
        throw new IllegalArgumentException("no se entiende: " + raw
                + " (mobs:<id>, skin:<archivo>, villager:<profesión>, wandering o npc:<id>)");
    }

    @Override
    public String toString() {
        return kind.name().toLowerCase(Locale.ROOT) + (value.isEmpty() ? "" : ":" + value);
    }
}
