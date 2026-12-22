package com.sack.rpgroll.cooking.model;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Un ítem por {@code tipo:id}, como en {@code /dar}: {@code minecraft:egg}, {@code rpgcooking:flour}. */
public record ItemRef(String type, String id) {

    /** El tipo de lo que trae Cooking. */
    public static final String OWN = "rpgcooking";
    public static final String VANILLA = "minecraft";
    private static final Pattern FORMAT = Pattern.compile("([a-z0-9_-]+):([a-z0-9_./-]+)");

    public static ItemRef parse(String text) {
        Matcher m = FORMAT.matcher(text == null ? "" : text.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("ítem no válido, se escribe tipo:id: " + text);
        }
        return new ItemRef(m.group(1), m.group(2));
    }

    public static ItemRef own(String id) {
        return new ItemRef(OWN, id);
    }

    public boolean isOwn() {
        return OWN.equals(type);
    }

    @Override
    public String toString() {
        return type + ":" + id;
    }
}
