package com.sack.rpgroll.mobs.overhaul.variant;

import java.util.Locale;
import java.util.Optional;

/** Lo que una variante no puede hacer o ser: {@code forbid:} en su archivo o en el de un rasgo. */
public enum Forbid {

    /** No se aplica a crías. */
    BABY,
    /** No se aplica a quien monta o lleva jinete. */
    RIDER,
    PICK_UP_ITEMS,
    /** Llevarse bloques, como el enderman. */
    PICK_UP_BLOCKS,
    BREAK_DOORS,
    BURN_IN_DAY,
    /** Convertirse en otra criatura (zombi en ahogado). */
    TRANSFORM,
    TELEPORT,
    TARGET_NON_PLAYERS;

    /** {@code pick-up-items}, {@code PICK_UP_ITEMS}… o vacío si no existe. */
    public static Optional<Forbid> of(String name) {
        try {
            return Optional.of(valueOf(name.trim().toUpperCase(Locale.ROOT).replace('-', '_')));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
