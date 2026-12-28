package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.ItemPusher;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.LongSupplier;

/** Los cajones y barriles pegados a un controlador, unos a otros. Solo hilo principal. */
public final class DrawerWall {
    static final int REACH = 16;
    static final int MOST = 128;
    /** Un cambio de confianza no avisa: se ve pasados estos ticks. */
    private static final int KEEP = 100;

    /** @param way los chunks por los que se llega, del controlador al cajón */
    public record Piece(Device device, List<ChunkKey> way) {}

    private record Seen(long until, List<Piece> all) {}

    private final ChunkIndex index;
    private final BiPredicate<Device, Device> mutual;
    private final LongSupplier now;
    private final Map<Device, Seen> seen = new WeakHashMap<>();

    /** @param mutual si el dueño de cada uno puede usar el otro; now, en ticks */
    public DrawerWall(ChunkIndex index, BiPredicate<Device, Device> mutual, LongSupplier now) {
        this.index = index;
        this.mutual = mutual;
        this.now = now;
    }

    /** Una pieza de almacén llegó o se fue. */
    public void changed() {
        seen.clear();
    }

    /** Los más cercanos antes, por las piezas que hay en medio. */
    public List<Piece> pieces(Device controller) {
        Seen was = seen.get(controller);
        if (was == null || now.getAsLong() >= was.until()) {
            was = new Seen(now.getAsLong() + KEEP, walk(controller));
            seen.put(controller, was);
        }
        return was.all().stream().filter(p -> ItemPusher.ready(p.device())).toList();
    }

    public List<Device> of(Device controller) {
        return pieces(controller).stream().map(Piece::device).toList();
    }

    private List<Piece> walk(Device controller) {
        List<Piece> queue = new ArrayList<>(List.of(new Piece(controller, List.of(controller.pos.chunk()))));
        Set<Device> visited = new HashSet<>(Set.of(controller));
        for (int i = 0; i < queue.size() && queue.size() <= MOST; i++) {
            Piece at = queue.get(i);
            for (BlockPos q : at.device().pos.neighbours()) {
                Device d = index.at(q).orElse(null);
                if (d == null || !(d.type instanceof DrawerType) || !near(controller.pos, q) || queue.size() > MOST) continue;
                if (!mutual.test(controller, d) || !visited.add(d)) continue;
                List<ChunkKey> way = at.way();
                if (!way.contains(q.chunk())) {
                    way = new ArrayList<>(way);
                    way.add(q.chunk());
                }
                queue.add(new Piece(d, List.copyOf(way)));
            }
        }
        return List.copyOf(queue.subList(1, queue.size()));
    }

    private static boolean near(BlockPos a, BlockPos b) {
        return Math.abs(a.x() - b.x()) <= REACH && Math.abs(a.y() - b.y()) <= REACH && Math.abs(a.z() - b.z()) <= REACH;
    }
}
