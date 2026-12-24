package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.ItemWork;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Lo común de las máquinas que trabajan en el bloque de delante: dueño conectado, redstone, chunk y permiso. La subclase
 * dice qué se puede hacer ahí.
 */
public abstract class FrontWork implements ItemWork {
    private static final int GRANTED = 100;
    private static final int DENIED = 200;

    private final WorldAccess world;
    /** Lo último que contestaron las protecciones: preguntar cuesta y se mira en cada pasada. No se guarda. */
    private final Map<DeviceView, Answer> answers = new WeakHashMap<>();

    private record Answer(BlockPos at, boolean yes, long until) { }

    protected FrontWork(WorldAccess world) {
        this.world = world;
    }

    /** Lo que toca hacer en {@code at}, su bloque de delante, sin contar con el permiso. El chunk está cargado. */
    protected abstract Step work(DeviceView d, BlockPos at);

    /** La pregunta a las protecciones. */
    protected abstract boolean allowed(DeviceView d, BlockPos at);

    @Override public final boolean front() { return true; }

    @Override public final Step next(DeviceView d) {
        if (!world.online(d.owner())) return Step.wait(DeviceState.LOCKED);
        BlockPos pos = ((Device) d).pos; // la base crea todos los dispositivos
        if (!Redstone.of(d).runs(world, pos)) return Step.wait(DeviceState.OFF);
        int face = Front.face(d);
        BlockPos at = pos.neighbours().get(face);
        if (!world.loaded(at)) return Step.wait(DeviceState.NO_INPUT);
        Step s = work(d, at);
        Plan p = s.plan();
        if (p == null) return s;
        Answer last = answers.get(d);
        boolean yes = last != null && last.at().equals(at) && world.now() < last.until() ? last.yes() : ask(d, at);
        // La cara va en la clave: girarla empieza de cero
        return yes ? Step.of(new Plan(face + ":" + p.key(), p.ticks(), p.energy(), p.commit())) : Step.wait(DeviceState.LOCKED);
    }

    /** Pregunta de verdad: siempre justo antes de actuar. */
    protected final boolean ask(DeviceView d, BlockPos at) {
        boolean yes = allowed(d, at);
        answer(d, at, yes);
        return yes;
    }

    /** Otro plugin lo canceló en el último momento: cuenta como una negativa. */
    protected final void refused(DeviceView d, BlockPos at) {
        answer(d, at, false);
    }

    private void answer(DeviceView d, BlockPos at, boolean yes) {
        answers.put(d, new Answer(at, yes, world.now() + (yes ? GRANTED : DENIED)));
    }
}
