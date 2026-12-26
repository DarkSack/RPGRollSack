package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceDisplays;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.pipe.SignalType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Los brazos de los cables y de las tuberías: 6 flags de {@code custom_model_data} en orden N, S, E, W, UP, DOWN (el índice que usa la
 * condición del modelo). Un brazo de cable sale hacia cada cara con un cable o un dispositivo con energía; uno de tubería,
 * hacia lo que dice {@link Pipes#arm} y, si lleva objetos, hacia los cofres. Solo hilo principal.
 * <p>
 * Cargar un chunk activa cada pieza por separado y cada activación toca 7 posiciones; por eso se apuntan y se dibujan
 * juntas en la vuelta siguiente del hilo principal, una vez cada una, y un cable cuyos brazos no cambian no se toca:
 * cada dibujo busca su display entre las entidades del chunk y manda el ítem nuevo a los clientes.
 */
public final class CableDisplays {
    private final ChunkIndex index;
    private final DeviceDisplays displays;
    private final Executor main;
    private final Logger log;
    private final Supplier<FluidsConfig> fluids;
    private final Predicate<BlockPos> chest;
    private final Set<BlockPos> pending = new LinkedHashSet<>();
    /** Lo último dibujado en cada posición; por objeto: un cable recolocado o recargado trae otro display. */
    private final Map<BlockPos, Drawn> drawn = new HashMap<>();

    private record Drawn(Device cable, List<Boolean> flags) {
    }

    /** {@code main}: la cola del hilo principal (MainQueue), que corre una vez por tick. */
    public CableDisplays(ChunkIndex index, DeviceDisplays displays, Executor main, Logger log) {
        this(index, displays, main, log, () -> FluidsConfig.NONE);
    }

    /** @param fluids los de fluids.yml: de ellos depende a qué llega un conducto */
    public CableDisplays(ChunkIndex index, DeviceDisplays displays, Executor main, Logger log, Supplier<FluidsConfig> fluids) {
        this(index, displays, main, log, fluids, p -> false);
    }

    /** @param chest si ahí hay un cofre; falso si su chunk no está cargado */
    public CableDisplays(ChunkIndex index, DeviceDisplays displays, Executor main, Logger log, Supplier<FluidsConfig> fluids,
                         Predicate<BlockPos> chest) {
        this.chest = chest;
        this.fluids = fluids;
        this.index = index;
        this.displays = displays;
        this.main = main;
        this.log = log;
    }

    /** Apunta el cable de {@code p} y los de sus 6 vecinas para redibujarlos; lo que no es cable no cambia. */
    public void refresh(BlockPos p) {
        boolean idle = pending.isEmpty();
        pending.add(p);
        pending.addAll(p.neighbours());
        if (idle) main.execute(this::drawPending);
    }

    private void drawPending() {
        List<BlockPos> todo = new ArrayList<>(pending);
        pending.clear();
        for (BlockPos p : todo) {
            try {
                draw(p);
            } catch (RuntimeException e) { // uno roto no deja sin dibujar al resto de la tanda
                log.log(Level.WARNING, "No se pudieron dibujar los brazos del cable en " + p, e);
            }
        }
    }

    private void draw(BlockPos p) {
        Device d = index.at(p).filter(x -> !(x.type instanceof Crossing) && (role(x) == EnergyRole.CABLE || tube(x))).orElse(null);
        if (d == null) {
            drawn.remove(p);
            return;
        }
        List<Boolean> flags = new ArrayList<>(6);
        for (BlockPos q : p.neighbours()) flags.add(connects(d, q, flags.size()));
        Drawn last = drawn.get(p);
        if (last != null && last.cable() == d && last.flags().equals(flags)) return;
        if (displays.flags(d, flags)) { // sin display (aún sin cargar) no se apunta: el próximo refresco lo reintenta
            drawn.put(p, new Drawn(d, flags));
        }
    }

    /** Uno ocupado se está rompiendo: ya salió de la red aunque siga en el índice hasta que termine. De uno de varios bloques, cualquier pieza. */
    private boolean connects(Device from, BlockPos q, int face) {
        Device to = index.whole(q).orElse(null);
        if (to == null) return Pipes.reachesChests(from) && chest.test(q);
        return Optional.of(to).filter(d -> !d.busy && d.usable()
                && (tube(from) ? Pipes.arm(from, d, face, fluids) : role(d) != null && Pipes.meets(d, Faces.opposite(face)))).isPresent();
    }

    private static boolean tube(Device d) { return d.type instanceof SignalType || Pipes.pipe(d); }

    private static EnergyRole role(Device d) {
        EnergySpec e = d.type.energy();
        return e == null ? null : e.role();
    }
}
