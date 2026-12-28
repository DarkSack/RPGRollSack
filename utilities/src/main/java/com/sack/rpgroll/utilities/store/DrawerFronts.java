package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Device;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** El objeto y la cifra del frente de los cajones en juego. Los cambios se dibujan juntos en cada {@link #tick}. Solo hilo principal. */
public final class DrawerFronts {
    public interface Canvas {
        /** Lo pone, o lo pone al día. */
        void draw(Device d);

        void erase(Device d);
    }

    private final Canvas canvas;
    private final Set<Device> shown = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Device> dirty = Collections.newSetFromMap(new IdentityHashMap<>());

    public DrawerFronts(Canvas canvas) {
        this.canvas = canvas;
    }

    public void show(Device d) {
        if (shown.add(d)) canvas.draw(d);
    }

    public void hide(Device d) {
        dirty.remove(d);
        if (shown.remove(d)) canvas.erase(d);
    }

    public void changed(Device d) {
        if (shown.contains(d)) dirty.add(d);
    }

    /** Dos veces por segundo. */
    public void tick() {
        if (dirty.isEmpty()) return;
        List<Device> now = List.copyOf(dirty);
        dirty.clear();
        now.forEach(canvas::draw);
    }

    /** Al apagar. */
    public void stop() {
        List.copyOf(shown).forEach(this::hide);
    }

    /** Corta desde diez mil y siempre hacia abajo: nunca enseña más de lo que hay. */
    static String amount(long n, Locale locale) {
        String unit = n < 10_000 ? "" : n < 1_000_000 ? " k" : " M";
        double shown = n < 10_000 ? n : n / (n < 1_000_000 ? 1e3 : 1e6);
        DecimalFormat f = new DecimalFormat(n >= 10_000 && shown < 100 ? "0.#" : "#,##0", DecimalFormatSymbols.getInstance(locale));
        f.setRoundingMode(RoundingMode.DOWN);
        return f.format(shown) + unit;
    }
}
