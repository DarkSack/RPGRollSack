package com.sack.rpgroll.cooking.crop;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lo plantado en un chunk, en bytes: los nombres van una vez, en una tabla. */
public final class CropCodec {

    private static final int VERSION = 1;
    private static final int NONE = -1;
    private static final int FRUIT = 1;
    private static final int BOOSTED = 2;
    private static final int RICH = 4;
    private static final int FINE = 8;
    private static final int SHELTERED = 16;

    private CropCodec() {
    }

    public static byte[] write(Field field) {
        List<String> names = new ArrayList<>();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(body); DataOutputStream head = new DataOutputStream(bytes)) {
            out.writeShort(field.plants.size());
            for (Map.Entry<Cell, Plant> e : field.plants.entrySet()) {
                Plant p = e.getValue();
                cell(out, e.getKey());
                out.writeShort(index(names, p.crop));
                out.writeByte(p.stage);
                out.writeByte((p.fruit ? FRUIT : 0) | (p.boosted ? BOOSTED : 0) | (p.rich ? RICH : 0) | (p.fine ? FINE : 0)
                        | (p.sheltered ? SHELTERED : 0));
                out.writeDouble(p.progress);
                out.writeLong(p.lastTick);
            }
            out.writeShort(field.soils.size());
            for (Map.Entry<Cell, Soil> e : field.soils.entrySet()) {
                cell(out, e.getKey());
                out.writeByte(e.getValue().fertility());
                out.writeShort(e.getValue().last() == null ? NONE : index(names, e.getValue().last()));
            }
            head.writeByte(VERSION);
            head.writeByte(names.size());
            for (String name : names) {
                head.writeUTF(name);
            }
            body.writeTo(head);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Si no se entienden, un campo bloqueado y vacío. */
    public static Field read(byte[] bytes) {
        Field field = new Field();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readByte() != VERSION) {
                return new Field(true);
            }
            String[] names = new String[in.readUnsignedByte()];
            for (int i = 0; i < names.length; i++) {
                names[i] = in.readUTF();
            }
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                Cell cell = cell(in);
                Plant plant = new Plant(names[in.readShort()], 0);
                plant.stage = in.readByte();
                int flags = in.readByte();
                plant.fruit = (flags & FRUIT) != 0;
                plant.boosted = (flags & BOOSTED) != 0;
                plant.rich = (flags & RICH) != 0;
                plant.fine = (flags & FINE) != 0;
                plant.sheltered = (flags & SHELTERED) != 0;
                plant.progress = in.readDouble();
                plant.lastTick = in.readLong();
                if (plant.stage < 0 || plant.stage > Crop.RIPE || !(plant.progress >= 0)) {
                    return new Field(true);
                }
                field.plants.put(cell, plant);
            }
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                Cell cell = cell(in);
                int fertility = in.readByte();
                int last = in.readShort();
                field.soils.put(cell, new Soil(fertility, last == NONE ? null : names[last]));
            }
            return in.read() < 0 ? field : new Field(true);
        } catch (IOException | IndexOutOfBoundsException e) {
            return new Field(true);
        }
    }

    private static int index(List<String> names, String name) {
        int at = names.indexOf(name);
        if (at < 0) {
            names.add(name);
            at = names.size() - 1;
        }
        return at;
    }

    private static void cell(DataOutputStream out, Cell cell) throws IOException {
        out.writeByte(cell.x() << 4 | cell.z());
        out.writeShort(cell.y());
    }

    private static Cell cell(DataInputStream in) throws IOException {
        int xz = in.readUnsignedByte();
        return new Cell(xz >> 4, in.readShort(), xz & 15);
    }
}
