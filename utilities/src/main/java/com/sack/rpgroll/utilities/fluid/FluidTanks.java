package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.FluidHandler;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.math.SafeMath;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiPredicate;

/**
 * Los depósitos de un dispositivo. Solo el hilo principal los toca.
 * <p>
 * Un depósito con capacidad 0, o con un índice que su tipo ya no tiene, está escondido: no admite ni da nada, pero lo que
 * tenga se conserva en {@link #snapshot()} y vuelve si el depósito vuelve. Por encima de su capacidad (la bajó un YAML)
 * solo se vacía.
 */
public final class FluidTanks implements FluidHandler {
    private final List<TankSpec> specs;
    private final BiPredicate<Integer, String> accepts;
    /** Lo que hay, también en los índices escondidos; sin entrada = vacío. */
    private final Map<Integer, FluidAmount> content = new HashMap<>();
    private boolean changed;

    /** @param accepts si un depósito de entrada o mixto admite ese fluido, y uno de salida vacío (el filtro del tipo) */
    public FluidTanks(List<TankSpec> specs, BiPredicate<Integer, String> accepts) {
        this.specs = List.copyOf(specs);
        this.accepts = accepts;
    }

    @Override public int size() { return specs.size(); }

    @Override public String fluid(int tank) {
        FluidAmount a = content.get(tank);
        return a == null ? null : a.fluid();
    }

    @Override public long amount(int tank) {
        FluidAmount a = content.get(tank);
        return a == null ? 0 : a.amount();
    }

    @Override public long capacity(int tank) {
        return tank >= 0 && tank < specs.size() ? specs.get(tank).capacity() : 0;
    }

    @Override public FluidRole role(int tank) {
        return tank >= 0 && tank < specs.size() ? specs.get(tank).role() : FluidRole.BUFFER;
    }

    /**
     * Al depósito que ya tiene ese fluido, aunque esté lleno, y si no hay ninguno al primero vacío: con dos entradas, un
     * fluido que llega sin parar no le quita el sitio al otro.
     */
    @Override public long fill(String fluid, long mB, boolean simulate) {
        int holder = holder(fluid);
        if (holder >= 0 && !accepts.test(holder, fluid)) return 0; // un tanque fijado a otro
        return holder >= 0 ? put(holder, fluid, mB, simulate) : fillInto(fluid, mB, simulate, FluidRole.INPUT, FluidRole.BUFFER);
    }

    /** Como {@link #fill}, pero en los depósitos de salida: lo que da una máquina. */
    public long fillOutput(String fluid, long mB, boolean simulate) {
        return fillInto(fluid, mB, simulate, FluidRole.OUTPUT, FluidRole.OUTPUT);
    }

    /** Como {@link #fill}, pero en ese depósito y no en otro (un clic con un cubo). */
    public long fillTank(int tank, String fluid, long mB, boolean simulate) {
        if (tank < 0 || tank >= specs.size() || !usable(tank, FluidRole.INPUT, FluidRole.BUFFER)) return 0;
        if (fluid == null || mB <= 0) return 0;
        if (!accepts.test(tank, fluid) || (fluid(tank) == null ? holder(fluid) >= 0 : !fluid.equals(fluid(tank)))) return 0;
        return put(tank, fluid, mB, simulate);
    }

    /** Si caben todos estos fluidos en los depósitos de salida, cada uno repartido entre los que haga falta. */
    public boolean fitsOutputs(Map<String, Long> fluids) {
        if (fluids.isEmpty()) return true;
        FluidTanks copy = new FluidTanks(specs, accepts);
        copy.content.putAll(content);
        return copy.fillOutputs(fluids);
    }

    /** Mete estos fluidos en los depósitos de salida; falso si alguno no entró entero (lo mira antes {@link #fitsOutputs}). */
    public boolean fillOutputs(Map<String, Long> fluids) {
        boolean all = true;
        for (Map.Entry<String, Long> e : fluids.entrySet()) {
            long left = e.getValue();
            while (left > 0) {
                long n = fillOutput(e.getKey(), left, false);
                if (n == 0) break;
                left -= n;
            }
            all &= left == 0;
        }
        return all;
    }

    /** Lo que hay de ese fluido en los depósitos de entrada que se ven. */
    public long inInputs(String fluid) {
        long have = 0;
        for (int i = 0; i < specs.size(); i++) {
            if (usable(i, FluidRole.INPUT, FluidRole.INPUT) && fluid.equals(fluid(i))) have = SafeMath.add(have, amount(i));
        }
        return have;
    }

    /** Gasta de los depósitos de entrada; quien llama ya miró {@link #inInputs}. */
    public void drainInputs(String fluid, long mB) {
        long left = mB;
        for (int i = 0; i < specs.size() && left > 0; i++) {
            if (usable(i, FluidRole.INPUT, FluidRole.INPUT) && fluid.equals(fluid(i))) left -= drain(i, left, false);
        }
    }

    /** El depósito de entrada o mixto con ese fluido y más sitio, o -1 (hay varios si un YAML volvió a enseñar uno escondido). */
    private int holder(String fluid) {
        int found = -1;
        for (int i = 0; i < specs.size(); i++) {
            if (usable(i, FluidRole.INPUT, FluidRole.BUFFER) && fluid != null && fluid.equals(fluid(i))
                    && (found < 0 || room(i) > room(found))) found = i;
        }
        return found;
    }

    private long fillInto(String fluid, long mB, boolean simulate, FluidRole a, FluidRole b) {
        if (fluid == null || mB <= 0) return 0;
        int target = -1;
        for (int i = 0; i < specs.size() && target < 0; i++) {
            if (usable(i, a, b) && fluid.equals(fluid(i)) && room(i) > 0) target = i;
        }
        for (int i = 0; i < specs.size() && target < 0; i++) {
            if (usable(i, a, b) && fluid(i) == null && accepts.test(i, fluid)) target = i;
        }
        return target < 0 ? 0 : put(target, fluid, mB, simulate);
    }

    private long put(int tank, String fluid, long mB, boolean simulate) {
        long moved = Math.max(0, Math.min(mB, room(tank)));
        if (!simulate && moved > 0) {
            content.put(tank, new FluidAmount(fluid, SafeMath.add(amount(tank), moved)));
            changed = true;
        }
        return moved;
    }

    private boolean usable(int i, FluidRole a, FluidRole b) {
        FluidRole r = specs.get(i).role();
        return specs.get(i).capacity() > 0 && (r == a || r == b);
    }

    private long room(int tank) {
        return Math.max(0, capacity(tank) - amount(tank));
    }

    @Override public long drain(int tank, long mB, boolean simulate) {
        if (mB <= 0 || capacity(tank) <= 0) return 0;
        long moved = Math.min(mB, amount(tank));
        if (!simulate && moved > 0) {
            long left = amount(tank) - moved;
            if (left == 0) content.remove(tank); else content.put(tank, new FluidAmount(fluid(tank), left));
            changed = true;
        }
        return moved;
    }

    /** Si cambió desde la última vez que se dio por guardado. */
    public boolean changed() { return changed; }

    public void setChanged(boolean c) { changed = c; }

    /** Todo lo que hay, con los escondidos; sin los vacíos. */
    public Map<Integer, FluidAmount> snapshot() {
        return Map.copyOf(new TreeMap<>(content));
    }

    /** Lo guardado; los índices que el tipo no tiene quedan escondidos. No marca cambios. */
    public void load(Map<Integer, FluidAmount> saved) {
        content.clear();
        saved.forEach((tank, a) -> {
            if (a != null && a.fluid() != null && a.amount() > 0) content.put(tank, a);
        });
    }
}
