package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Un extremo de un enlace (tipo {@code link} de blocks/): el que envía, el que recibe o uno que hace lo que diga su menú. */
public final class LinkType implements Crossing {
    /** BOTH: envía o recibe, según su menú. */
    public enum Role {
        SEND, RECEIVE, BOTH;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** El de ese nombre en {@code role}, o null. */
        public static Role of(Object name) {
            for (Role r : values()) if (r.id().equals(name)) return r;
            return null;
        }
    }

    private static final String RECEIVING = "receiving";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Predicate<Device> working;
    private final Role role;
    private final boolean dimensional;
    private final EnergySpec energy;

    /** @param working si ahora pasa por él algo o podría */
    public LinkType(BlockDef def, EnergyConfig config, Supplier<BlockLook> look, Predicate<Device> working) {
        this.def = def;
        this.look = look;
        this.working = working;
        this.role = Role.of(def.yaml().get("role")); // BlockFile ya los miró
        this.dimensional = "dimensional".equals(def.yaml().get("reach"));
        this.energy = Crossing.reserve(config, def.tier());
    }

    public Role role() { return role; }

    /** Si une mundos, en vez de dos sitios del mismo. */
    public boolean dimensional() { return dimensional; }

    public boolean sends(DeviceView d) { return role == Role.SEND || role == Role.BOTH && d.data(RECEIVING) == null; }

    public boolean receives(DeviceView d) { return !sends(d); }

    /** De enviar a recibir y al revés; solo en uno que hace las dos cosas. */
    public static void flip(DeviceView d) {
        if (d.type() instanceof LinkType t && t.role == Role.BOTH) d.data(RECEIVING, t.sends(d) ? "1" : null);
    }

    @Override public void tick(DeviceView d, long elapsed) {
        DeviceState is = !working.test((Device) d) ? DeviceState.OFF // la base crea todos los dispositivos
                : role == Role.BOTH && receives(d) ? DeviceState.PROCESSING : DeviceState.ON;
        if (d.state() != is) d.setState(is);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    /** PROCESSING: uno que hace las dos cosas y está recibiendo. */
    @Override public String model(DeviceState s) {
        BlockLook l = look.get();
        return s == DeviceState.PROCESSING && l.whole() != null ? l.whole() : s == DeviceState.ON || s == DeviceState.PROCESSING ? l.modelOn() : l.model();
    }

    @Override public int tickInterval() { return 10; }
    @Override public LimitGroup limitGroup() { return LimitGroup.TRANSPORT; }
    @Override public EnergySpec energy() { return energy; }
}
