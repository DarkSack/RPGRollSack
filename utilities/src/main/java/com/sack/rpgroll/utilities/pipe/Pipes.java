package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.Front;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Qué se une a una tubería. */
public final class Pipes {
    private static final DeviceGrid.Part PIPE = new DeviceGrid.Part(EnergyRole.CABLE, 0);
    private static final DeviceGrid.Part DEVICE = new DeviceGrid.Part(EnergyRole.CONSUMER, 0);

    private Pipes() {}

    /** Las tuberías unen; de ellas cuelga todo lo que tiene inventario. */
    public static Optional<DeviceGrid.Part> part(Device d) {
        if (d.type instanceof SwitchType && !SwitchType.open(d)) return Optional.empty();
        if (pipe(d)) return Optional.of(PIPE);
        return d.type.inventorySize() > 0 ? Optional.of(DEVICE) : Optional.empty();
    }

    /** Tubería o interruptor. */
    public static boolean pipe(Device d) {
        return d.type instanceof PipeType || d.type instanceof SwitchType;
    }

    /** Lo que cuelga de las redes de una pieza. */
    public record View(int pipes, List<Device> ends, int machines) {}

    /** Las redes que tocan esa posición, juntas; null si no hay ninguna. */
    public static View view(DeviceGrid grid, BlockPos p) {
        var nets = grid.graph().networksOf(p);
        if (nets.isEmpty()) return null;
        int pipes = 0;
        Set<Device> hanging = new LinkedHashSet<>();
        for (var n : nets) {
            pipes += n.cables().size();
            hanging.addAll(grid.at(n.consumers()));
        }
        List<Device> ends = hanging.stream().filter(d -> d.type instanceof EndType)
                .sorted(Comparator.comparing((Device d) -> d.type.id()).thenComparing(d -> d.pos.x()).thenComparing(d -> d.pos.z())
                        .thenComparing(d -> d.pos.y())).toList();
        return new View(pipes, ends, hanging.size() - ends.size());
    }

    /** El frente de un extremo es para su cofre. */
    public static int closed(Device d) {
        return d.type instanceof EndType ? Front.face(d) : -1;
    }

    /** Si una tubería saca un brazo hacia lo que tiene en esa cara; hacia un interruptor, también cerrado. */
    public static boolean arm(Device to, int face) {
        return (pipe(to) || part(to).isPresent()) && closed(to) != Faces.opposite(face);
    }
}
