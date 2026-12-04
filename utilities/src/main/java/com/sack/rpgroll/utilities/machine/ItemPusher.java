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

    public void push(DeviceView view) {
        Device d = (Device) view; // la base crea todos los dispositivos
        List<BlockPos> around = null;
        for (int face = 0; face < 6; face++) {
            if (Faces.mode(d, face) != Faces.Mode.OUT) continue;
            if (around == null) around = d.pos.neighbours();
            Device to = index.at(around.get(face)).orElse(null);
            if (to != null && admits(to, Faces.opposite(face)) && mutual.test(d, to)
                    && (move(d, to) | fluids.test(d, to))) {
                d.markDirty();
                to.markDirty();
                moved.accept(d, to);
            }
        }
    }

    /** PENDING no: si la colocación falla, lo que lleve dentro se pierde. */
    private static boolean admits(Device to, int face) {
        return !to.busy && to.state != DeviceState.PENDING
                && (!Faces.has(to.type) || Faces.mode(to, face) == Faces.Mode.IN);
    }

    private static boolean move(Device from, Device to) {
        if (!(from.type instanceof MachineType m) || to.inventory.size() == 0) return false; // solo ellas tienen salidas
        boolean any = false;
        int end = MachineType.OUTPUT + m.spec().outputSlots();
        for (int i = MachineType.OUTPUT; i < end; i++) { // las escondidas no salen
            ItemStack s = from.inventory.get(i);
            int in = s.getAmount() > 0 ? to.inventory.insert(s, false) : 0;
            if (in > 0) {
                from.inventory.extract(i, in, false);
                any = true;
            }
        }
        return any;
    }
}
