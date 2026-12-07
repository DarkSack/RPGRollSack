package com.sack.rpgroll.dungeons.structure.nbt;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * Escritor NBT mínimo (big-endian, comprimido con gzip), lo justo para una plantilla de estructura de Minecraft.
 * Admite {@code Integer} (TAG_Int), {@code String} (TAG_String), {@code Map<String, ?>} (TAG_Compound) y
 * {@code List<?>} (TAG_List, con el tipo de su primer elemento; vacía, TAG_End). Vive en Dungeons y no en la Lib
 * para no exigir una Lib más nueva que la 1.1.14.
 */
public final class NbtWriter {

    private static final int TAG_END = 0;
    private static final int TAG_INT = 3;
    private static final int TAG_STRING = 8;
    private static final int TAG_LIST = 9;
    private static final int TAG_COMPOUND = 10;

    private NbtWriter() {
    }

    /** La raíz es un compound sin nombre. */
    public static byte[] gzip(Map<String, ?> root) {

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(TAG_COMPOUND);
            out.writeUTF("");
            writeCompound(out, root);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        return bytes.toByteArray();
    }

    private static void writeCompound(DataOutputStream out, Map<?, ?> map) throws IOException {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object value = entry.getValue();
            out.writeByte(typeOf(value));
            out.writeUTF(String.valueOf(entry.getKey()));
            writeValue(out, value);
        }
        out.writeByte(TAG_END);
    }

    private static void writeValue(DataOutputStream out, Object value) throws IOException {
        switch (value) {
            case Integer number -> out.writeInt(number);
            case String text -> out.writeUTF(text);
            case Map<?, ?> map -> writeCompound(out, map);
            case List<?> list -> {
                int elementType = list.isEmpty() ? TAG_END : typeOf(list.get(0));
                out.writeByte(elementType);
                out.writeInt(list.size());
                for (Object element : list) {
                    if (typeOf(element) != elementType) {
                        throw new IllegalArgumentException("lista NBT con tipos mezclados");
                    }
                    writeValue(out, element);
                }
            }
            default -> throw new IllegalArgumentException("tipo NBT no admitido: " + value);
        }
    }

    private static int typeOf(Object value) {
        return switch (value) {
            case Integer ignored -> TAG_INT;
            case String ignored -> TAG_STRING;
            case Map<?, ?> ignored -> TAG_COMPOUND;
            case List<?> ignored -> TAG_LIST;
            case null, default -> throw new IllegalArgumentException("tipo NBT no admitido: " + value);
        };
    }
}
