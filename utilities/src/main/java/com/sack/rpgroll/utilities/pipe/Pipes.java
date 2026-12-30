package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.order.ProcessorType;
import java.util.function.Supplier;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.store.ControllerType;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.store.RangeType;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.world.Front;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Qué se une a una tubería. */
public final class Pipes {
    private static final DeviceGrid.Part PIPE = new DeviceGrid.Part(EnergyRole.CABLE, 0);
    private static final int ALL = 63;
    private static final DeviceGrid.Part DEVICE = new DeviceGrid.Part(EnergyRole.CONSUMER, 0);

    private Pipes() {}

    /** En la red de objetos. */
    public static Optional<DeviceGrid.Part> part(Device d) {
        return part(d, Carry.ITEM, () -> FluidsConfig.NONE);
    }

    /** Lo que es en esa red: los que la llevan unen, y de ellos cuelga lo que puede usarla. */
    public static Optional<DeviceGrid.Part> part(Device d, Carry c, Supplier<FluidsConfig> fluids) {
        if (d.type instanceof SwitchType && !SwitchType.open(d)) return Optional.empty();
        if (pipe(d, c)) return Optional.of(PIPE);
        return uses(d, c, fluids) ? Optional.of(DEVICE) : Optional.empty();
    }

    /** Tubería, interruptor, conducto, válvula, enlace o puente. */
    public static boolean pipe(Device d) {
        return d.type instanceof PipeType || d.type instanceof SwitchType || d.type instanceof ConduitType || d.type instanceof Crossing || apart(d);
    }

    /** Si une a la red de un indexador los cofres que toca. */
    public static boolean reachesChests(Device d) { return !(d.type instanceof Crossing) && pipe(d, Carry.ITEM); }

    /** Lo que separa dos redes: una válvula. */
    public static boolean apart(Device d) { return d.type instanceof ValveType; }

    /** Si une en esa red. */
    public static boolean pipe(Device d, Carry c) {
        if (d.type instanceof Crossing) return true;
        if (d.type instanceof ConduitType t) return t.carries().contains(c);
        return apart(d) ? c == Carry.FLUID || c == Carry.EXPERIENCE : pipe(d) && c == Carry.ITEM;
    }

    /** Lo que se une a las tuberías para saber de la red, y no recibe nada. */
    static boolean looks(Device d) { return sees(d.type) || d.type instanceof RangeType; }

    /** Lo que mira qué cofres hay en su red, y recuerda los que ahora no están cargados. */
    public static boolean sees(DeviceType t) { return t instanceof IndexerType || t instanceof MonitorType; }

    /** Lo que tiene inventario, un depósito para algo de eso o energía. */
    private static boolean uses(Device d, Carry c, Supplier<FluidsConfig> fluids) {
        return switch (c) {
            case ITEM -> d.type.inventorySize() > 0 || d.type instanceof StoreType || looks(d);
            case ENERGY -> d.type.energy() != null;
            case EXPERIENCE -> d.type.usesFluid(d, Experience.FLUID);
            case FLUID -> !d.type.tanks().isEmpty() && fluids.get().fluids().keySet().stream()
                    .anyMatch(f -> !f.equals(Experience.FLUID) && d.type.usesFluid(d, f));
        };
    }

    /**
     * Lo que cuelga de las redes de una pieza.
     *
     * @param indexers lo que mira qué hay: indexadores, terminales y monitores
     * @param ranges   transmisores de alcance
     * @param processors los que hacen pedidos
     * @param stores   cajones, cofres mejorados, controladores y papeleras
     */
    public record View(int pipes, List<Device> ends, List<Device> indexers, List<Device> ranges, List<Device> processors, int drives, int stores, int machines) {}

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
        List<Device> indexers = hanging.stream().filter(d -> sees(d.type)).toList();
        List<Device> ranges = hanging.stream().filter(d -> d.type instanceof RangeType).toList();
        List<Device> processors = hanging.stream().filter(d -> d.type instanceof ProcessorType).toList();
        int drives = (int) hanging.stream().filter(d -> d.type instanceof DriveType).count();
        int stores = (int) hanging.stream().filter(d -> d.type instanceof StoreType && !(d.type instanceof DriveType) || d.type instanceof ControllerType || d.type instanceof TrashType).count();
        return new View(pipes, ends, indexers, ranges, processors, drives, stores,
                hanging.size() - ends.size() - indexers.size() - ranges.size() - processors.size() - drives - stores);
    }

    /** Un bit por cara cerrada: el frente de un extremo es para su cofre, y un puente es de la red que tiene delante. */
    public static int closed(Device d) {
        int front = 1 << Front.face(d);
        return d.type instanceof EndType ? front : d.type instanceof BridgeType ? ALL & ~front : 0;
    }

    /** Si se une a algo por esa cara, aunque sea a otra red: un puente, por delante y por detrás. */
    public static boolean meets(Device d, int face) {
        if (d.type instanceof BridgeType) return face >> 1 == Front.face(d) >> 1; // van por parejas
        return (closed(d) & 1 << face) == 0;
    }

    /** Si una tubería, un conducto o un cable de señales saca un brazo hacia lo que tiene en esa cara; hacia un interruptor, también cerrado. */
    public static boolean arm(Device from, Device to, int face, Supplier<FluidsConfig> fluids) {
        if (from.type instanceof SignalType) return to.type instanceof SignalType || Signals.listens(to); // se oye por cualquier cara
        if (!meets(to, Faces.opposite(face))) return false;
        for (Carry c : Carry.values()) if (pipe(from, c) && (pipe(to, c) || uses(to, c, fluids))) return true;
        return false;
    }
}
