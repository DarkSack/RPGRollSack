package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.WorldAccess;

import java.util.List;
import java.util.function.Function;

/**
 * Si el dueño de un extremo puede tocar el cofre de su frente. Solo se puede preguntar con él conectado, así que la última
 * respuesta se guarda en la pieza, con el sitio por el que se preguntó.
 */
public final class ChestPermit {
    public enum Answer { YES, NO, UNKNOWN }

    private static final String KEY = "chest_ok";

    private final WorldAccess world;
    private final Function<BlockPos, List<BlockPos>> halves;

    /** @param halves las mitades del cofre de esa posición */
    public ChestPermit(WorldAccess world, Function<BlockPos, List<BlockPos>> halves) {
        this.world = world;
        this.halves = halves;
    }

    /** El cofre que tiene delante. */
    public static BlockPos chest(Device d) {
        return d.pos.neighbours().get(Front.face(d));
    }

    /** UNKNOWN hasta la primera respuesta sobre ese cofre. */
    public Answer of(Device d) {
        String s = d.data(KEY);
        String where = where(d);
        if (s == null || !s.startsWith(where)) return Answer.UNKNOWN;
        return s.endsWith("+") ? Answer.YES : Answer.NO;
    }

    /** Con el dueño fuera no cambia nada. */
    public void ask(Device d) {
        BlockPos at = chest(d);
        if (!world.online(d.owner) || !world.loaded(at)) return;
        // La otra mitad puede estar en el terreno de otro.
        boolean may = halves.apply(at).stream().allMatch(p -> world.loaded(p) && world.mayBreak(d.owner, p));
        String now = where(d) + (may ? "+" : "-");
        if (!now.equals(d.data(KEY))) d.data(KEY, now);
    }

    private static String where(Device d) {
        BlockPos p = chest(d);
        return p.world() + " " + p.x() + " " + p.y() + " " + p.z() + " ";
    }
}
