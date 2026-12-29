package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.multiblock.Body;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.MonitorType;
import org.bukkit.block.BlockFace;

/** La cara por la que trabaja una máquina, o la que da a quien puso una de varios bloques, en el orden de {@code BlockPos.neighbours()}: N, S, E, W, UP, DOWN. */
public final class Front {
    private static final String KEY = "front";
    private static final int FACES = 6;
    private static final int UP = 4;
    private static final int DOWN = 5;
    /** Desde qué inclinación cuenta como mirar arriba o abajo. */
    private static final int STEEP = 50;
    /** El giro de cada cara lateral: el cliente da media vuelta al modelo de un ItemDisplay, así que la entidad mira al revés. */
    private static final int[] YAW = {0, 180, 90, 270};

    private Front() {}

    public static boolean has(DeviceType t) {
        return t instanceof WorkMachine m && m.front() || t instanceof EndType || t instanceof BridgeType || side(t);
    }

    /** Si su frente es siempre una cara lateral, la que mira a quien la pone. */
    private static boolean side(DeviceType t) {
        return Body.of(t) != null || t instanceof DrawerType || t instanceof ChestType || t instanceof DriveType || t instanceof MonitorType;
    }

    /** La cara hacia la que mira un jugador. */
    public static int of(float yaw, float pitch) {
        if (pitch <= -STEEP) return UP;
        if (pitch >= STEEP) return DOWN;
        return switch (Math.floorMod(Math.round(yaw / 90), 4)) {
            case 0 -> 1;
            case 1 -> 3;
            case 2 -> 0;
            default -> 2;
        };
    }

    /** Esa dirección como cara; null, al norte. */
    public static int toward(BlockFace f) {
        return switch (f) {
            case SOUTH -> 1;
            case EAST -> 2;
            case WEST -> 3;
            case UP -> UP;
            case DOWN -> DOWN;
            case null, default -> 0;
        };
    }

    /** El frente de una de varios bloques: la cara lateral que mira a quien la pone. */
    public static int facing(float yaw) {
        return of(yaw, 0) ^ 1; // van por parejas
    }

    /** El que le toca a ese tipo al colocarlo. */
    public static int looking(DeviceType t, float yaw, float pitch) {
        return side(t) ? facing(yaw) : of(yaw, pitch);
    }

    public static int face(DeviceView d) {
        String s = d.data(KEY);
        return s != null && s.length() == 1 && s.charAt(0) >= '0' && s.charAt(0) < '0' + FACES ? s.charAt(0) - '0' : 0;
    }

    /** La gira y la redibuja. */
    public static void set(DeviceView d, int face) {
        d.data(KEY, String.valueOf(face));
        ((Device) d).redraw(); // la base crea todos los dispositivos
    }

    public static void turn(DeviceView d, int step) {
        set(d, Math.floorMod(face(d) + step, FACES));
    }

    /** El giro de la entidad para que el frente del modelo, que está en +Z, quede en esa cara. */
    public static float yaw(int face) {
        return face < UP ? YAW[face] : 0;
    }

    public static float pitch(int face) {
        return face == UP ? 90 : face == DOWN ? -90 : 0;
    }
}
