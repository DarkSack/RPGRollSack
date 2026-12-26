package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyGraph;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

/** Lo que cuelga de cada red de una clase y por qué caras la toca, mientras no cambie ninguna. Solo hilo principal. */
final class Hangers {
    record Hanging(Device device, boolean[] faces) {
        /** Si toca la red por alguna cara en ese modo. */
        boolean touches(Faces.Mode mode) {
            for (int f = 0; f < 6; f++) if (faces[f] && Faces.mode(device, f) == mode) return true;
            return false;
        }

        /** Si la red puede meterle algo: por una cara en entrada, o por cualquiera si no tiene caras. */
        boolean admits() { return !Faces.has(device.type) || touches(Faces.Mode.IN); }
    }

    /** {@code turn}: el último al que le tocó, por grupo; de sobra para las tres prioridades de los objetos. */
    record Net(List<Hanging> all, int[] turn) {}

    private final Carry carry;
    private final DeviceGrid grid;
    private final Map<Long, Net> nets = new HashMap<>();
    /** A qué redes se pasa desde cada una, por las válvulas que las separan. */
    private final Map<Long, Set<EnergyGraph.Network>> next = new HashMap<>();
    private long version = -1;

    Hangers(Carry carry, DeviceGrid grid) {
        this.carry = carry;
        this.grid = grid;
    }

    /** Las redes que toca por las caras que valen. */
    Set<EnergyGraph.Network> networks(Device d, IntPredicate faces) {
        Set<EnergyGraph.Network> out = new LinkedHashSet<>();
        for (BlockPos p : grid.positions(d)) {
            List<BlockPos> around = p.neighbours();
            for (int f = 0; f < 6; f++) {
                if (faces.test(f) && tube(p, around.get(f))) out.addAll(grid.graph().networksOf(around.get(f)));
            }
        }
        return out;
    }

    private boolean tube(BlockPos device, BlockPos q) {
        Device t = grid.at(q);
        return t != null && Pipes.pipe(t, carry) && grid.linked(device, q);
    }

    /** Olvida lo de antes si algo entró o salió. */
    private void update() {
        if (version == grid.version()) return;
        version = grid.version();
        nets.clear();
        next.clear();
        for (BlockPos p : grid.apart()) for (BlockPos q : p.neighbours()) {
            if (!grid.borders(p, q)) continue;
            EnergyGraph.Network a = grid.graph().networkOf(p).orElseThrow();
            EnergyGraph.Network b = grid.graph().networkOf(q).orElseThrow();
            next.computeIfAbsent(a.id(), k -> new LinkedHashSet<>()).add(b);
            next.computeIfAbsent(b.id(), k -> new LinkedHashSet<>()).add(a);
        }
    }

    /** Las redes vecinas; de una de conductos, siempre las de sus válvulas. */
    Set<EnergyGraph.Network> next(EnergyGraph.Network n) {
        update();
        return next.getOrDefault(n.id(), Set.of());
    }

    /** La válvula que es esa red ella sola, o null. */
    Device apart(EnergyGraph.Network n) {
        if (n.cables().size() != 1) return null;
        Device d = grid.at(n.cables().iterator().next());
        return Pipes.apart(d) ? d : null;
    }

    Net net(EnergyGraph.Network n) {
        update();
        return nets.computeIfAbsent(n.id(), id -> {
            List<Hanging> all = new ArrayList<>();
            for (Device d : grid.at(n.consumers())) {
                boolean[] faces = new boolean[6];
                for (BlockPos p : grid.positions(d)) {
                    List<BlockPos> around = p.neighbours();
                    for (int f = 0; f < 6; f++) faces[f] |= tube(p, around.get(f)) && n.cables().contains(around.get(f));
                }
                all.add(new Hanging(d, faces));
            }
            return new Net(all, new int[]{-1, -1, -1});
        });
    }
}
