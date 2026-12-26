package com.sack.rpgroll.vehicles.store;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lo que un chunk lleva apuntado de lo que se picó en él. Va en sus propios datos, así que Paper lo guarda a la vez que sus
 * bloques: dice hasta dónde llegó el mundo.
 *
 * @param last el número de la última rotura
 * @param open las que la base aún no había confirmado al apuntarlo, con su mineral
 */
public record ChunkDug(long last, List<Entry> open) {
    public record Entry(long seq, UUID vehicle, int x, int y, int z, List<byte[]> items) {}

    public static final ChunkDug NONE = new ChunkDug(0, List.of());

    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(1); // versión
            out.writeLong(last);
            out.writeInt(open.size());
            for (Entry e : open) {
                out.writeLong(e.seq());
                out.writeLong(e.vehicle().getMostSignificantBits());
                out.writeLong(e.vehicle().getLeastSignificantBits());
                out.writeInt(e.x());
                out.writeInt(e.y());
                out.writeInt(e.z());
                out.writeInt(e.items().size());
                for (byte[] i : e.items()) {
                    out.writeInt(i.length);
                    out.write(i);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // en memoria: no pasa
        }
        return bytes.toByteArray();
    }

    /** {@link #NONE} si no hay nada o no se entiende. */
    public static ChunkDug decode(byte[] data) {
        if (data == null) return NONE;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            if (in.readByte() != 1) return NONE;
            long last = in.readLong();
            List<Entry> open = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) {
                long seq = in.readLong();
                UUID vehicle = new UUID(in.readLong(), in.readLong());
                int x = in.readInt(), y = in.readInt(), z = in.readInt();
                List<byte[]> items = new ArrayList<>();
                for (int k = in.readInt(); k > 0; k--) items.add(in.readNBytes(in.readInt()));
                open.add(new Entry(seq, vehicle, x, y, z, List.copyOf(items)));
            }
            return new ChunkDug(last, List.copyOf(open));
        } catch (IOException | RuntimeException e) {
            return NONE;
        }
    }
}
