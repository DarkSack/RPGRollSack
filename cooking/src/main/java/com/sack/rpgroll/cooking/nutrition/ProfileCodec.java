package com.sack.rpgroll.cooking.nutrition;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** El perfil en bytes, para el PDC del jugador. */
public final class ProfileCodec {

    private static final int VERSION = 1;

    private ProfileCodec() {
    }

    public static byte[] write(Profile p) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeByte(Nutrient.values().length);
            for (Nutrient n : Nutrient.values()) {
                out.writeDouble(p.bars.get(n));
            }
            out.writeShort(p.tried.size());
            for (String dish : p.tried) {
                out.writeUTF(dish);
            }
            out.writeByte(p.recent.size());
            for (String dish : p.recent) {
                out.writeUTF(dish);
            }
            active(out, p.food);
            active(out, p.drink);
            out.writeDouble(p.health);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Si no se entienden, un perfil bloqueado. */
    public static Profile read(byte[] bytes) {
        Profile p = new Profile(0);
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readByte() != VERSION || in.readByte() != Nutrient.values().length) {
                return locked();
            }
            for (Nutrient n : Nutrient.values()) {
                p.bars = p.bars.with(n, in.readDouble());
            }
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                p.tried.add(in.readUTF());
            }
            for (int n = in.readUnsignedByte(); n > 0; n--) {
                p.recent.add(in.readUTF());
            }
            p.food = active(in);
            p.drink = active(in);
            p.health = in.readDouble();
            return in.read() < 0 && p.bars.equals(p.bars.clamped()) ? p : locked();
        } catch (IOException e) {
            return locked();
        }
    }

    private static Profile locked() {
        return new Profile(0, true);
    }

    private static void active(DataOutputStream out, Profile.Active active) throws IOException {
        out.writeInt(active == null ? 0 : active.ticksLeft());
        if (active != null) {
            out.writeUTF(active.effect());
        }
    }

    private static Profile.Active active(DataInputStream in) throws IOException {
        int ticks = in.readInt();
        return ticks <= 0 ? null : new Profile.Active(in.readUTF(), ticks);
    }
}
