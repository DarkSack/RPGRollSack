package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.StationKind;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Una estación en bytes: primero la versión, luego los números y al final todos los ítems juntos. */
public final class StationCodec<S> {

    /** 1: sin cocinero. 2 (0.6.0): cada tanda y cada pedido llevan el suyo. */
    static final byte VERSION = 2;

    /** @param state null si no se sabe leer */
    public record Saved<S>(StationState<S> state, int facing) {
    }

    private final Function<List<S>, byte[]> writeItems;
    private final Function<byte[], List<S>> readItems;

    /** Las listas llevan null en los huecos vacíos, y tienen que volver igual. */
    public StationCodec(Function<List<S>, byte[]> writeItems, Function<byte[], List<S>> readItems) {
        this.writeItems = writeItems;
        this.readItems = readItems;
    }

    public byte[] write(StationState<S> state, int facing) {
        List<S> items = new ArrayList<>(state.outputs());
        items.add(state.utensil());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeByte(facing);
            out.writeUTF(state.kind().id());
            uuid(out, state.owner());
            out.writeInt(state.water());
            out.writeInt(state.milk());
            out.writeInt(state.fuel());
            out.writeLong(state.lastTick());
            Running<S> running = state.running();
            out.writeBoolean(running != null);
            if (running != null) {
                out.writeUTF(running.recipe());
                out.writeBoolean(running.by() != null);
                if (running.by() != null) {
                    uuid(out, running.by());
                }
                hand(out, running.hand());
                out.writeInt(running.total());
                out.writeInt(running.done());
                out.writeUTF(running.heat().name());
                items(out, items, running.spent());
                items(out, items, running.outputs());
            }
            out.writeInt(state.queue().size());
            for (Order<S> order : state.queue()) {
                out.writeUTF(order.recipe());
                uuid(out, order.by());
                hand(out, order.hand());
                out.writeInt(order.batches().size());
                for (List<S> batch : order.batches()) {
                    items(out, items, batch);
                }
            }
            byte[] blob = writeItems.apply(items);
            out.writeInt(blob.length);
            out.write(blob);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Sin estado si no se entiende: es de otra versión, está roto o un ítem ya no se puede leer. */
    public Saved<S> read(byte[] bytes) {
        try {
            return bytes.length == 0 || bytes[0] < 1 || bytes[0] > VERSION ? new Saved<>(null, 0) : decode(bytes);
        } catch (IOException | RuntimeException e) {
            return new Saved<>(null, 0);
        }
    }

    private Saved<S> decode(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            boolean cooks = in.readByte() >= 2;
            int facing = in.readByte();
            StationKind kind = StationKind.byId(in.readUTF()).orElse(null);
            if (kind == null) {
                return new Saved<>(null, 0);
            }
            StationState<S> state = new StationState<>(kind, uuid(in));
            state.water(in.readInt());
            state.milk(in.readInt());
            state.fuel(in.readInt());
            state.lastTick(in.readLong());

            // Los ítems van al final: antes se apunta cuántos lleva cada parte.
            String recipe = null;
            UUID cook = null;
            Hand hand = Hand.NONE;
            int total = 0;
            int done = 0;
            Heat heat = Heat.NONE;
            int spent = 0;
            int made = 0;
            if (in.readBoolean()) {
                recipe = in.readUTF();
                cook = cooks && in.readBoolean() ? uuid(in) : null;
                hand = cooks ? hand(in) : Hand.NONE;
                total = in.readInt();
                done = in.readInt();
                heat = Heat.valueOf(in.readUTF());
                spent = in.readInt();
                made = in.readInt();
            }
            record Head(String recipe, UUID by, Hand hand, int[] sizes) {
            }
            List<Head> heads = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) {
                String id = in.readUTF();
                UUID by = uuid(in);
                Hand brings = cooks ? hand(in) : Hand.NONE;
                int batches = in.readInt();
                if (batches > in.available()) {
                    throw new IOException("tandas: " + batches);
                }
                int[] sizes = new int[batches];
                for (int i = 0; i < sizes.length; i++) {
                    sizes[i] = in.readInt();
                }
                heads.add(new Head(id, by, brings, sizes));
            }

            List<S> items = readItems.apply(in.readNBytes(in.readInt()));
            for (int i = 0; i < StationState.OUTPUTS; i++) {
                state.output(i, items.get(i));
            }
            state.utensil(items.get(StationState.OUTPUTS));
            int at = StationState.OUTPUTS + 1;
            if (recipe != null) {
                state.running(new Running<>(recipe, cook, hand, items.subList(at, at + spent),
                        items.subList(at + spent, at + spent + made), total, done, heat));
                at += spent + made;
            }
            for (Head head : heads) {
                List<List<S>> batches = new ArrayList<>();
                for (int size : head.sizes()) {
                    batches.add(items.subList(at, at + size));
                    at += size;
                }
                state.add(new Order<>(head.recipe(), head.by(), head.hand(), batches));
            }
            return new Saved<>(state, facing);
        }
    }

    private static <S> void items(DataOutputStream out, List<S> all, List<S> some) throws IOException {
        out.writeInt(some.size());
        all.addAll(some);
    }

    private static void uuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits());
        out.writeLong(id.getLeastSignificantBits());
    }

    private static void hand(DataOutputStream out, Hand hand) throws IOException {
        out.writeDouble(hand.points());
        out.writeDouble(hand.speed());
        out.writeDouble(hand.xp());
    }

    private static Hand hand(DataInputStream in) throws IOException {
        return new Hand(in.readDouble(), in.readDouble(), in.readDouble());
    }

    private static UUID uuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }
}
