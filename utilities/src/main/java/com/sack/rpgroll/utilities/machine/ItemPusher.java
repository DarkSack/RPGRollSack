package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** Pasa la salida de un dispositivo (ítems y fluidos) a los pegados a sus caras de salida. Solo hilo principal. */
public final class ItemPusher {
    private final ChunkIndex index;
    private final BiPredicate<Device, Device> mutual;
    private final BiConsumer<Device, Device> moved;
    private final BiPredicate<Device, Device> fluids;

    /**
     * @param mutual si el dueño de cada uno puede usar el otro
     * @param moved  recibe el origen y el destino después de cada movimiento, para guardarlos juntos
     * @param fluids pasa los fluidos del origen al destino y dice si pasó algo
     */
    public ItemPusher(ChunkIndex index, BiPredicate<Device, Device> mutual, BiConsumer<Device, Device> moved,
                      BiPredicate<Device, Device> fluids) {
        this.index = index;
        this.mutual = mutual;
        this.moved = moved;
        this.fluids = fluids;
    }

    /** Qué ranuras salen y por qué caras. */
    @FunctionalInterface
    public interface Rule {
        boolean sends(int face, int slot);
    }

    /** Lo terminado de una máquina, por todas sus caras de salida; de los demás, solo sus fluidos. */
    public void push(DeviceView view) {
        // Las escondidas no salen
        int end = view.type() instanceof WorkMachine m ? MachineType.OUTPUT + m.outputSlots() : 0;
        push(view, (face, slot) -> slot >= MachineType.OUTPUT && slot < end, Integer.MAX_VALUE);
    }

    /** Lo que diga {@code rule}, como mucho {@code max} ítems, y los fluidos. Devuelve cuántos ítems pasaron. */
    public int push(DeviceView view, Rule rule, int max) {
        Device d = (Device) view; // la base crea todos los dispositivos
        List<BlockPos> around = null;
        int moved = 0;
        for (int face = 0; face < 6; face++) {
            if (Faces.mode(d, face) != Faces.Mode.OUT) continue;
            if (around == null) around = d.pos.neighbours();
            Device to = index.at(around.get(face)).orElse(null);
            if (to == null || !admits(to, Faces.opposite(face)) || !mutual.test(d, to)) continue;
            int items = move(d, to, face, rule, max - moved);
            if (items > 0 | fluids.test(d, to)) {
                d.markDirty();
                to.markDirty();
                this.moved.accept(d, to);
                moved += items;
            }
        }
        return moved;
    }

    /** PENDING no: si la colocación falla, lo que lleve dentro se pierde. */
    private static boolean admits(Device to, int face) {
        return !to.busy && to.state != DeviceState.PENDING
                && (!Faces.has(to.type) || Faces.mode(to, face) == Faces.Mode.IN);
    }

    private static int move(Device from, Device to, int face, Rule rule, int max) {
        if (to.inventory.size() == 0) return 0;
        int moved = 0;
        for (int i = 0; i < from.inventory.size() && moved < max; i++) {
            if (!rule.sends(face, i)) continue;
            ItemStack s = from.inventory.extract(i, max - moved, true); // hasta lo que queda por mover
            int in = s.getAmount() > 0 ? to.inventory.insert(s, false) : 0;
            if (in > 0) {
                from.inventory.extract(i, in, false);
                moved += in;
            }
        }
        return moved;
    }
}
