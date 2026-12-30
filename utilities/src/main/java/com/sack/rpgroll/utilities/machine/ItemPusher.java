package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.store.StoreType;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;

/** Pasa la salida de un dispositivo (ítems y fluidos) a los pegados a sus caras de salida. Solo hilo principal. */
public final class ItemPusher {
    private final ChunkIndex index;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final Fluids fluids;
    private final Route route;

    /**
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     */
    public ItemPusher(ChunkIndex index, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved, Fluids fluids) {
        this(index, mutual, moved, fluids, (d, face, s) -> 0);
    }

    /** @param route las redes de tuberías que tocan una cara; van después de las máquinas pegadas a ella */
    public ItemPusher(ChunkIndex index, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                      Fluids fluids, Route route) {
        this.route = route;
        this.index = index;
        this.mutual = mutual;
        this.moved = moved;
        this.fluids = fluids;
    }

    /** Lleva una pila por la red que toca esa cara: cuánto entró en algún sitio, 0 si no hay red. */
    @FunctionalInterface
    public interface Route {
        int send(Device from, int face, ItemStack s);
    }

    /** Los fluidos de un empuje. */
    @FunctionalInterface
    public interface Fluids {
        /** Al pegado a una cara: cuánto pasó. */
        long move(Device from, Device to);

        /** Por los conductos que tocan esa cara, después de {@code already} mB a los pegados. */
        default void route(Device from, int face, long already) { }
    }

    /** Qué ranuras salen y por qué caras. */
    @FunctionalInterface
    public interface Rule {
        boolean sends(int face, int slot);
    }

    /** Lo terminado de una máquina, por todas sus caras de salida; de los demás, solo sus fluidos. Devuelve cuántos ítems salieron. */
    public int push(DeviceView view) {
        // Las escondidas no salen
        int end = view.type() instanceof WorkMachine m ? MachineType.OUTPUT + m.outputSlots() : 0;
        boolean held = Turn.held(view) != null; // lo que hace para un pedido lo recoge su procesador
        return push(view, (face, slot) -> !held && slot >= MachineType.OUTPUT && slot < end, Integer.MAX_VALUE);
    }

    /** Todo el inventario de un dispositivo sin caras, por las seis. Devuelve cuántos ítems salieron. */
    public int pushAll(DeviceView view) {
        return push((Device) view, (face, slot) -> true, Integer.MAX_VALUE, face -> true);
    }

    /** Lo que diga {@code rule}, como mucho {@code max} ítems, y los fluidos. Devuelve cuántos ítems pasaron. */
    public int push(DeviceView view, Rule rule, int max) {
        Device d = (Device) view; // la base crea todos los dispositivos
        return push(d, rule, max, face -> Faces.mode(d, face) == Faces.Mode.OUT);
    }

    private int push(Device d, Rule rule, int max, java.util.function.IntPredicate out) {
        int moved = 0;
        for (int face = 0; face < 6; face++) {
            if (!out.test(face)) continue;
            long liquid = 0;
            for (Device to : index.around(d, face)) {
                if (!admits(to, Faces.opposite(face)) || !mutual.test(d, to)) continue;
                int items = to.type instanceof StoreType t ? move(d, face, rule, max - moved, s -> t.insert(to, s, false))
                        : to.inventory.size() == 0 || !Turn.open(to) ? 0 : move(d, face, rule, max - moved, s -> to.inventory.insert(s, false));
                long wet = fluids.move(d, to);
                liquid += wet;
                if (items > 0 || wet > 0) {
                    d.markDirty();
                    to.markDirty();
                    this.moved.accept(d, to);
                    moved += items;
                }
            }
            int through = face;
            moved += move(d, face, rule, max - moved, s -> route.send(d, through, s));
            fluids.route(d, face, liquid);
        }
        return moved;
    }

    /** Si puede recibir algo. PENDING no: si la colocación falla, lo que lleve dentro se pierde. */
    public static boolean ready(Device to) {
        return !to.busy && to.usable() && to.state != DeviceState.PENDING;
    }

    /** Un extremo de tubería no: solo guarda su tarjeta. */
    private static boolean admits(Device to, int face) {
        return ready(to) && !(to.type instanceof EndType) && (!Faces.has(to.type) || Faces.mode(to, face) == Faces.Mode.IN);
    }

    private static int move(Device from, int face, Rule rule, int max, ToIntFunction<ItemStack> to) {
        int moved = 0;
        for (int i = 0; i < from.inventory.size() && moved < max; i++) {
            if (!rule.sends(face, i)) continue;
            ItemStack s = from.inventory.extract(i, max - moved, true); // hasta lo que queda por mover
            int in = s.getAmount() > 0 ? to.applyAsInt(s) : 0;
            if (in > 0) {
                from.inventory.extract(i, in, false);
                moved += in;
            }
        }
        return moved;
    }
}
