package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.Front;

import java.util.Optional;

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

    /** El frente de un extremo es para su cofre. */
    public static int closed(Device d) {
        return d.type instanceof EndType ? Front.face(d) : -1;
    }

    /** Si una tubería saca un brazo hacia lo que tiene en esa cara; hacia un interruptor, también cerrado. */
    public static boolean arm(Device to, int face) {
        return (pipe(to) || part(to).isPresent()) && closed(to) != Faces.opposite(face);
    }
}
