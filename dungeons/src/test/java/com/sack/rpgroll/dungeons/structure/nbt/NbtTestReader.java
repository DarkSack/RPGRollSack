package com.sack.rpgroll.dungeons.structure.nbt;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Lector NBT mínimo, solo para las pruebas: lo que escribe {@link NbtWriter} y nada más. */
final class NbtTestReader {

    private NbtTestReader() {
    }

    static Map<String, Object> read(byte[] gzipped) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(gzipped)))) {
            int type = in.readByte();
            if (type != 10) {
                throw new IOException("la raíz no es un compound: " + type);
            }
            in.readUTF();
            return compound(in);
        }
    }

    private static Map<String, Object> compound(DataInputStream in) throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        while (true) {
            int type = in.readByte();
            if (type == 0) {
                return map;
            }
            String name = in.readUTF();
            map.put(name, value(type, in));
        }
    }

    private static Object value(int type, DataInputStream in) throws IOException {
        return switch (type) {
            case 3 -> in.readInt();
            case 8 -> in.readUTF();
            case 9 -> {
                int elementType = in.readByte();
                int length = in.readInt();
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < length; i++) {
                    list.add(value(elementType, in));
                }
                yield list;
            }
            case 10 -> compound(in);
            default -> throw new IOException("tipo NBT no previsto: " + type);
        };
    }
}
