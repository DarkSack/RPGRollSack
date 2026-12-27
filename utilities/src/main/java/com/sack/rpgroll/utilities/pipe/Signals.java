package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.network.DeviceGrid;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Qué redes de cable de señales están encendidas: aquellas en las que a alguna pieza le llega redstone del juego. Solo hilo principal. */
public final class Signals {
    private static final DeviceGrid.Part CABLE = new DeviceGrid.Part(EnergyRole.CABLE, 0);
    private static final DeviceGrid.Part LISTENER = new DeviceGrid.Part(EnergyRole.CONSUMER, 0);

    private final DeviceGrid grid;
    private final Predicate<BlockPos> vanilla;
    private Map<Long, Net> nets = new HashMap<>();
    private long version = -1;

    private static final class Net {
        final List<BlockPos> cables;
        boolean on;
        /** Por dónde le llegaba la última vez. */
        BlockPos source;
        int next;
        /** Cuántas van miradas desde que se quedó sin ella. */
        int seen;
        /** A cuántas les falta ponerles el estado. */
        int paint;

        Net(List<BlockPos> cables) {
            this.cables = cables;
            this.paint = cables.size();
        }
    }

    /** @param vanilla si a esa posición le llega redstone del juego */
    public Signals(DeviceGrid grid, Predicate<BlockPos> vanilla) {
        this.grid = grid;
        this.vanilla = vanilla;
    }

    /** Lo que es cada uno en la red de señales. */
    public static Optional<DeviceGrid.Part> part(Device d) {
        return d.type instanceof SignalType ? Optional.of(CABLE) : listens(d) ? Optional.of(LISTENER) : Optional.empty();
    }

    /** Los que ya miran la redstone. */
    public static boolean listens(Device d) {
        return d.type instanceof SwitchType || d.type instanceof EndType || d.type instanceof Crossing || Pipes.apart(d)
                || d.type instanceof WorkMachine m && m.redstone();
    }

    /** Un tick: una décima parte de cada red; de una encendida, solo la pieza por la que le llega. */
    public void tick() {
        update();
        for (Net n : nets.values()) {
            if (n.source != null) {
                if (vanilla.test(n.source)) {
                    show(n, true);
                    continue;
                }
                n.source = null;
                n.seen = 0;
            }
            for (int i = (n.cables.size() + 9) / 10; i > 0 && n.source == null; i--) {
                BlockPos p = n.cables.get(n.next);
                n.next = (n.next + 1) % n.cables.size();
                n.seen++;
                if (vanilla.test(p)) n.source = p;
            }
            show(n, n.source != null || n.on && n.seen < n.cables.size());
        }
    }

    /** Enciende o apaga la red, y pone el estado de una décima parte de sus cables si aún les falta. */
    private void show(Net n, boolean on) {
        if (n.on != on) n.paint = n.cables.size();
        n.on = on;
        DeviceState is = on ? DeviceState.ON : DeviceState.OFF;
        for (int i = (n.cables.size() + 9) / 10; i > 0 && n.paint > 0; i--) {
            Device d = grid.at(n.cables.get(--n.paint));
            if (d != null && d.state() != is) d.setState(is);
        }
    }

    /** Con otras redes, cada trozo sigue como estaba hasta que se mire entero. */
    private void update() {
        if (version == grid.version()) return;
        version = grid.version();
        Map<BlockPos, Net> lit = new HashMap<>();
        for (Net n : nets.values()) if (n.on) n.cables.forEach(p -> lit.put(p, n));
        nets = new HashMap<>();
        for (EnergyGraph.Network g : grid.graph().networks()) {
            Net n = new Net(List.copyOf(g.cables()));
            for (BlockPos p : n.cables) {
                Net was = lit.get(p);
                if (was == null) continue;
                n.on = true;
                if (p.equals(was.source)) n.source = p;
            }
            nets.put(g.id(), n);
        }
    }

    /** Si algún cable de señales que toca, por cualquiera de sus piezas, está encendido; de un cable, si lo está él. */
    public boolean on(BlockPos device) {
        update();
        Device d = grid.at(device);
        if (d == null) return false;
        for (BlockPos p : grid.positions(d)) for (EnergyGraph.Network g : grid.graph().networksOf(p)) if (nets.get(g.id()).on) return true;
        return false;
    }

    /** Por dónde le llega a la red de ese cable, si está encendida. */
    public Optional<BlockPos> source(BlockPos cable) {
        update();
        return grid.graph().networkOf(cable).map(g -> nets.get(g.id())).filter(n -> n.on).map(n -> n.source);
    }
}
