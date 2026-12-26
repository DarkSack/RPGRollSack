package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

/** Un destello entre el cofre y su extremo cuando mueve algo: naranja si sale y azul si entra, con un tope para todo el servidor. */
public final class PipeFx {
    static final int PER_TICK = 20;
    private static final int NEAR = 16;
    private static final Color OUT = Color.fromRGB(0xFF9A30);
    private static final Color IN = Color.fromRGB(0x4CB8FF);
    /** Justo por fuera del bloque. */
    private static final double EDGE = 0.6;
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

    /** Un borde de la junta desde el centro del extremo: en medio lo tapan los dos bloques. De lado, el de arriba y los dos de los costados. */
    static double[] spot(int face, int pick) {
        int[] side = SIDE[face];
        double[] at = {side[0] * 0.5, side[1] * 0.5, side[2] * 0.5};
        if (side[1] == 0 && pick == 0) at[1] = EDGE;
        else at[side[0] == 0 ? 0 : 2] = pick == 1 ? EDGE : -EDGE;
        return at;
    }

    private static void spark(Device end, boolean out) {
        List<Player> near = new ArrayList<>(); // el buscador de Particle recorre las entidades, y aquí sobran
        for (Player p : end.location().getWorld().getPlayers()) if (p.getLocation().distanceSquared(end.location()) < NEAR * NEAR) near.add(p);
        if (near.isEmpty()) return;
        double[] by = spot(Front.face(end), ThreadLocalRandom.current().nextInt(3));
        Location at = end.location().add(0.5 + by[0], 0.5 + by[1], 0.5 + by[2]);
        Particle.DUST.builder().location(at).count(4).offset(0.1, 0.1, 0.1).color(out ? OUT : IN, 0.7f).receivers(near).spawn();
    }
}
