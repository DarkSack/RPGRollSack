package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.util.Vector;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** Un destello entre el cofre y su extremo cuando mueve algo: naranja si sale y azul si entra, con un tope para todo el servidor. */
public final class PipeFx {
    static final int PER_TICK = 20;
    private static final int NEAR = 16;
    private static final Color OUT = Color.fromRGB(0xFF9A30);
    private static final Color IN = Color.fromRGB(0x4CB8FF);
    private static final int[][] SIDE = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

    private final BooleanSupplier on;
    private final LongSupplier now;
    private final BiConsumer<Device, Boolean> show;
    private long tick = -1;
    private int shown;

    public PipeFx(BooleanSupplier on, LongSupplier now) {
        this(on, now, PipeFx::spark);
    }

    PipeFx(BooleanSupplier on, LongSupplier now, BiConsumer<Device, Boolean> show) {
        this.on = on;
        this.now = now;
        this.show = show;
    }

    /** @param out si salió del cofre */
    public void moved(Device end, boolean out) {
        if (!on.getAsBoolean()) return;
        long t = now.getAsLong();
        if (t != tick) {
            tick = t;
            shown = 0;
        }
        if (shown++ < PER_TICK) show.accept(end, out);
    }

    private static void spark(Device end, boolean out) {
        int[] side = SIDE[Front.face(end)];
        Location at = end.location().add(0.5, 0.5, 0.5).add(new Vector(side[0], side[1], side[2]).multiply(0.55));
        Particle.DUST.builder().location(at).count(4).offset(0.14, 0.14, 0.14).color(out ? OUT : IN, 0.7f).receivers(NEAR).spawn();
    }
}
