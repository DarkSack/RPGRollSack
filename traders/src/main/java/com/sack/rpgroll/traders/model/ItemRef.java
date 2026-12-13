package com.sack.rpgroll.traders.model;

import java.util.Locale;

/** Referencia {@code tipo:id} del registro Things de la Lib; sin tipo es vanilla. */
public record ItemRef(String type, String id) {

    public static ItemRef parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("item vacío");
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        int colon = s.indexOf(':');
        if (colon < 0) {
            return new ItemRef("minecraft", s);
        }
        if (colon == 0 || colon == s.length() - 1) {
            throw new IllegalArgumentException("item mal escrito: " + raw);
        }
        return new ItemRef(s.substring(0, colon), s.substring(colon + 1));
    }

    @Override
    public String toString() {
        return type + ":" + id;
    }
}
