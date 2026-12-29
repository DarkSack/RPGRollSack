package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** El objeto y la cifra del frente de los cajones y los monitores con alguien cerca. Lo cambiado se dibuja junto, dos veces por segundo. Solo hilo principal. */
public final class DrawerFronts {
    public interface Canvas {
        /** Lo pone, o lo pone al día. */
        void draw(Device d);

        void erase(Device d);
    }

    /** Con alguien a menos de NEAR se ponen y sin nadie a menos de FAR se quitan. El cliente los dibuja a 16 ({@link BukkitFronts}). */
    private static final int NEAR = 24;
    private static final int FAR = 28;
    /** Ticks entre dos vistas a quién está cerca y a lo que cambió. */
    private static final int LOOK = 10;
    /** Cuántos cajones se ponen en un tick al entrar en una sala llena. */
    static final int PER_TICK = 20;

    private final Canvas canvas;
    private final Supplier<List<BlockPos>> eyes;
    private final Map<ChunkKey, Set<Device>> here = new HashMap<>();
    private final Set<Device> waiting = new LinkedHashSet<>();
    private final Set<Device> shown = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Device> dirty = Collections.newSetFromMap(new IdentityHashMap<>());
    private int turn;

    /** @param eyes dónde está cada jugador */
    public DrawerFronts(Canvas canvas, Supplier<List<BlockPos>> eyes) {
        this.canvas = canvas;
        this.eyes = eyes;
    }

    public void show(Device d) {
        here.computeIfAbsent(d.pos.chunk(), k -> new HashSet<>()).add(d);
        if (near(d, eyes.get(), NEAR)) waiting.add(d);
    }

    public void hide(Device d) {
        here.computeIfPresent(d.pos.chunk(), (k, all) -> all.remove(d) && all.isEmpty() ? null : all);
        waiting.remove(d);
        erase(d);
    }

    private void erase(Device d) {
        dirty.remove(d);
        if (shown.remove(d)) canvas.erase(d);
    }

    public void changed(Device d) {
        if (shown.contains(d)) dirty.add(d);
    }

    /** Cada tick. */
    public void tick() {
        if (here.isEmpty()) return;
        if (++turn % LOOK == 0) {
            look();
            List<Device> now = List.copyOf(dirty);
            dirty.clear();
            now.forEach(canvas::draw);
        }
        Iterator<Device> it = waiting.iterator();
        for (int i = 0; i < PER_TICK && it.hasNext(); i++) {
            Device d = it.next();
            it.remove();
            if (shown.add(d)) canvas.draw(d);
        }
    }

    private void look() {
        List<BlockPos> who = eyes.get();
        for (Device d : List.copyOf(shown)) if (!near(d, who, FAR)) erase(d);
        waiting.removeIf(d -> !near(d, who, NEAR));
        int around = (NEAR >> 4) + 1;
        for (BlockPos p : who) {
            for (int x = -around; x <= around; x++) for (int z = -around; z <= around; z++) {
                for (Device d : here.getOrDefault(new ChunkKey(p.world(), (p.x() >> 4) + x, (p.z() >> 4) + z), Set.of())) {
                    if (!shown.contains(d) && near(d, List.of(p), NEAR)) waiting.add(d);
                }
            }
        }
    }

    private static boolean near(Device d, List<BlockPos> who, int blocks) {
        for (BlockPos p : who) {
            long x = p.x() - d.pos.x();
            long y = p.y() - d.pos.y();
            long z = p.z() - d.pos.z();
            if (x * x + y * y + z * z <= blocks * blocks && p.world().equals(d.pos.world())) return true;
        }
        return false;
    }

    /** Al apagar. */
    public void stop() {
        List.copyOf(shown).forEach(this::erase);
        here.clear();
        waiting.clear();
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
