package com.sack.rpgroll.traders.reputation;

import java.util.Optional;

/** Con quién se tiene trato: un comerciante (por tipo, no cada uno de los puestos en el mundo) o una facción. */
public record Target(Kind kind, String id) {

    public enum Kind { TRADER, FACTION }

    public static Target trader(String id) {
        return new Target(Kind.TRADER, id);
    }

    public static Target faction(String id) {
        return new Target(Kind.FACTION, id);
    }

    /** Como se guarda en la base. */
    public String key() {
        return (kind == Kind.TRADER ? "trader:" : "faction:") + id;
    }

    static Optional<Target> ofKey(String key) {
        return key.startsWith("trader:") ? Optional.of(trader(key.substring("trader:".length())))
                : key.startsWith("faction:") ? Optional.of(faction(key.substring("faction:".length())))
                : Optional.empty();
    }
}
