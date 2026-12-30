package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceView;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** El turno de una máquina: el pedido para el que trabaja y lo que permite su dueño. Va en sus datos. Solo hilo principal. */
public final class Turn {
    /** SHARE: acaba lo suyo y deja el sitio. FREE_ONLY: solo si está vacía. */
    public enum Mode { SHARE, FREE_ONLY, NO }

    /** ASKED: acaba lo suyo y no recibe más. HELD: solo hace lo del pedido. */
    public enum Phase { ASKED, HELD }

    /**
     * @param recipe lo que hace; vacío si aún no se sabe
     * @param todo   cuántas veces le falta hacerla
     * @param made   cuántas hizo y nadie ha recogido
     * @param since  desde cuándo está así, en milisegundos
     */
    public record Held(UUID processor, UUID order, Phase phase, String recipe, long todo, long made, long since) {
        public Held give(String recipe, long n, long now) { return new Held(processor, order, Phase.HELD, recipe, todo + n, made, now); }

        Held did(long n) { return new Held(processor, order, phase, recipe, Math.max(0, todo - n), made + n, since); }
    }

    private static final String MODE = "orders";
    private static final String KEY = "order";

    private Turn() {}

    /** Sin elegir, da turno. */
    public static Mode mode(DeviceView d) {
        String raw = d.data(MODE);
        for (Mode m : Mode.values()) if (m.name().equalsIgnoreCase(raw)) return m;
        return Mode.SHARE;
    }

    /** Pasa a la siguiente, en círculo. */
    public static void cycle(DeviceView d, int step) {
        Mode next = Mode.values()[Math.floorMod(mode(d).ordinal() + step, Mode.values().length)];
        d.data(MODE, next == Mode.SHARE ? null : next.name().toLowerCase(Locale.ROOT));
    }

    /** Su reserva; una que no se entiende no cuenta. */
    public static Optional<Held> of(DeviceView d) {
        String raw = d.data(KEY);
        if (raw == null) return Optional.empty();
        String[] f = raw.split("\\|", 7);
        try {
            return Optional.of(new Held(UUID.fromString(f[1]), UUID.fromString(f[2]), Phase.valueOf(f[0]), f[6], Long.parseLong(f[3]),
                    Long.parseLong(f[4]), Long.parseLong(f[5])));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) { // tocada a mano
            return Optional.empty();
        }
    }

    /** Si ya solo hace lo de un pedido, cuál; si no, null. */
    public static Held held(DeviceView d) {
        return d.data(KEY) == null ? null : of(d).filter(h -> h.phase() == Phase.HELD).orElse(null);
    }

    /** Si recibe por las tuberías y de las máquinas pegadas. */
    public static boolean open(DeviceView d) { return of(d).isEmpty(); }

    /** Null la suelta. */
    public static void set(DeviceView d, Held h) {
        d.data(KEY, h == null ? null : String.join("|", h.phase().name(), h.processor().toString(), h.order().toString(), String.valueOf(h.todo()),
                String.valueOf(h.made()), String.valueOf(h.since()), h.recipe()));
    }
}
