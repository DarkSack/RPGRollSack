package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Una estación en bytes: primero la versión, luego los números y al final todos los ítems juntos. */
public final class StationCodec<S> {

    /**
     * 1: sin cocinero. 2 (0.6.0): cada tanda y cada pedido llevan el suyo. 3 (0.7.0): y el pedido en cadena del que son; una
     * despensa, quién la abre y los que guarda.
     */
    static final byte VERSION = 3;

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
                ticket(out, running.ticket());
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
                ticket(out, order.ticket());
            }
            if (state.kind() == StationKind.PANTRY) {
                pantry(out, items, state);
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
            int version = in.readByte();
            boolean cooks = version >= 2;
            boolean chains = version >= 3;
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
            Ticket ticket = null;
            if (in.readBoolean()) {
                recipe = in.readUTF();
                cook = cooks && in.readBoolean() ? uuid(in) : null;
                hand = cooks ? hand(in) : Hand.NONE;
                total = in.readInt();
                done = in.readInt();
                heat = Heat.valueOf(in.readUTF());
                spent = in.readInt();
                made = in.readInt();
                ticket = chains ? ticket(in) : null;
            }
            record Head(String recipe, UUID by, Hand hand, int[] sizes, Ticket ticket) {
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
                heads.add(new Head(id, by, brings, sizes, chains ? ticket(in) : null));
            }
            List<ChainHead> orders = kind == StationKind.PANTRY ? pantry(in, state) : List.of();

            List<S> items = readItems.apply(in.readNBytes(in.readInt()));
            int slots = kind.slots();
            for (int i = 0; i < slots; i++) {
                state.output(i, items.get(i));
            }
            state.utensil(items.get(slots));
            int at = slots + 1;
            if (recipe != null) {
                state.running(new Running<>(recipe, cook, hand, items.subList(at, at + spent),
                        items.subList(at + spent, at + spent + made), total, done, heat, ticket));
                at += spent + made;
            }
            for (Head head : heads) {
                List<List<S>> batches = new ArrayList<>();
                for (int size : head.sizes()) {
                    batches.add(items.subList(at, at + size));
                    at += size;
                }
                state.add(new Order<>(head.recipe(), head.by(), head.hand(), batches, head.ticket()));
            }
            for (ChainHead head : orders) {
                state.add(new Chain<>(head.id(), head.by(), head.recipe(), head.batches(), head.steps(), head.spots(),
                        items.subList(at, at + head.pool()), head.closing()));
                at += head.pool();
            }
            return new Saved<>(state, facing);
        }
    }

    private record ChainHead(UUID id, UUID by, String recipe, int batches, boolean closing, List<Chain.Step> steps, List<Chain.Spot> spots,
            int pool) {
    }

    private void pantry(DataOutputStream out, List<S> items, StationState<S> state) throws IOException {
        out.writeByte(state.access().ordinal());
        out.writeInt(state.trusted().size());
        for (Map.Entry<UUID, String> friend : state.trusted().entrySet()) {
            uuid(out, friend.getKey());
            out.writeUTF(friend.getValue());
        }
        out.writeInt(state.chains().size());
        for (Chain<S> chain : state.chains()) {
            uuid(out, chain.id());
            uuid(out, chain.by());
            out.writeUTF(chain.recipe());
            out.writeInt(chain.batches());
            out.writeBoolean(chain.closing());
            out.writeInt(chain.steps().size());
            for (Chain.Step step : chain.steps()) {
                out.writeUTF(step.recipe());
                hand(out, step.hand());
                out.writeInt(step.total());
                out.writeInt(step.left().size());
                for (Map<ItemRef, Integer> batch : step.left()) {
                    out.writeByte(batch.size());
                    for (Map.Entry<ItemRef, Integer> part : batch.entrySet()) {
                        out.writeUTF(part.getKey().toString());
                        out.writeInt(part.getValue());
                    }
                }
            }
            out.writeInt(chain.spots().size());
            for (Chain.Spot spot : chain.spots()) {
                out.writeInt(spot.x());
                out.writeInt(spot.y());
                out.writeInt(spot.z());
            }
            items(out, items, chain.pool());
        }
    }

    private List<ChainHead> pantry(DataInputStream in, StationState<S> state) throws IOException {
        state.access(StationState.Access.values()[in.readByte()]);
        for (int n = in.readInt(); n > 0; n--) {
            state.trust(uuid(in), in.readUTF());
        }
        List<ChainHead> out = new ArrayList<>();
        for (int n = in.readInt(); n > 0; n--) {
            UUID id = uuid(in);
            UUID by = uuid(in);
            String recipe = in.readUTF();
            int batches = in.readInt();
            boolean closing = in.readBoolean();
            List<Chain.Step> steps = new ArrayList<>();
            for (int s = in.readInt(); s > 0; s--) {
                String of = in.readUTF();
                Hand hand = hand(in);
                int total = in.readInt();
                List<Map<ItemRef, Integer>> left = new ArrayList<>();
                for (int b = in.readInt(); b > 0; b--) {
                    Map<ItemRef, Integer> batch = new LinkedHashMap<>();
                    for (int p = in.readByte(); p > 0; p--) {
                        ItemRef ref = ItemRef.parse(in.readUTF());
                        batch.put(ref, in.readInt());
                    }
                    left.add(batch);
                }
                steps.add(new Chain.Step(of, hand, total, left));
            }
            List<Chain.Spot> spots = new ArrayList<>();
            for (int s = in.readInt(); s > 0; s--) {
                spots.add(new Chain.Spot(in.readInt(), in.readInt(), in.readInt()));
            }
            out.add(new ChainHead(id, by, recipe, batches, closing, steps, spots, in.readInt()));
        }
        return out;
    }

    private static void ticket(DataOutputStream out, Ticket ticket) throws IOException {
        out.writeBoolean(ticket != null);
        if (ticket != null) {
            uuid(out, ticket.chain());
            out.writeInt(ticket.x());
            out.writeInt(ticket.y());
            out.writeInt(ticket.z());
        }
    }

    private static Ticket ticket(DataInputStream in) throws IOException {
        return in.readBoolean() ? new Ticket(uuid(in), in.readInt(), in.readInt(), in.readInt()) : null;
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
