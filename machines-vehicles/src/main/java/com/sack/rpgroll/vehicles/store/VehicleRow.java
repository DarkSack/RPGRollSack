package com.sack.rpgroll.vehicles.store;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

/**
 * Un vehículo como está en la base.
 *
 * @param world   null = en forma de ítem
 * @param modules {@code ranura=módulo} separados por punto y coma
 * @param cargo   una entrada por ranura; null = vacía
 * @param fluid   lo que lleva el depósito; null = vacío
 * @param made    lo que lleva el de lo procesado; null = vacío
 */
public record VehicleRow(UUID id, String type, UUID owner, String world, double x, double y, double z, float yaw, long energy,
                         String modules, int options, byte[][] cargo, String fluid, long mB, String made, long madeMb, long lastUsed) {

    static byte[] pack(byte[][] slots) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(slots.length);
            for (byte[] s : slots) {
                out.writeInt(s == null ? -1 : s.length);
                if (s != null) out.write(s);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // en memoria: no pasa
        }
        return bytes.toByteArray();
    }

    static byte[][] unpack(byte[] data) throws IOException {
        if (data == null) return new byte[0][];
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            byte[][] slots = new byte[in.readInt()][];
            for (int i = 0; i < slots.length; i++) {
                int n = in.readInt();
                if (n >= 0) slots[i] = in.readNBytes(n);
            }
            return slots;
        }
    }
}
