package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.WorldAccess;
import org.bukkit.Material;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Interruptor (tipo {@code switch} de blocks/): una tubería que se cierra. Un clic lo abre o lo cierra, y mientras le llega
 * señal está al revés. Cerrado no une nada.
 */
public final class SwitchType implements DeviceType {
    private static final String CLOSED = "closed";
    /** La última señal vista: al cargar el chunk entra en la red como estaba. */
    private static final String SIGNAL = "signal";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final WorldAccess world;
    private final Consumer<Device> changed;

    /** @param changed se abrió o se cerró: su red cambia */
    public SwitchType(BlockDef def, Supplier<BlockLook> look, WorldAccess world, Consumer<Device> changed) {
        this.def = def;
        this.look = look;
        this.world = world;
        this.changed = changed;
    }

    /** Si ahora une. */
    public static boolean open(DeviceView d) {
        return (d.data(CLOSED) == null) == (d.data(SIGNAL) == null);
    }

    /** Un clic. */
    public void toggle(Device d) {
        flip(d, CLOSED);
    }

    private void flip(Device d, String key) {
        d.data(key, d.data(key) == null ? "1" : null);
        changed.accept(d);
        show(d);
    }

    private static void show(Device d) {
        DeviceState is = open(d) ? DeviceState.ON : DeviceState.OFF;
        if (d.state != is) d.setState(is);
    }

    @Override public void tick(DeviceView view, long elapsed) {
        Device d = (Device) view; // la base crea todos los dispositivos
        if (world.powered(d.pos) != (d.data(SIGNAL) != null)) flip(d, SIGNAL);
        show(d); // recién colocado aún no lo ha dicho
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public int tickInterval() { return 10; }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
