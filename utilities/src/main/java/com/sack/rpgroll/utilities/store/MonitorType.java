package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.ZoneWorld;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Monitor (tipo {@code monitor}): enseña cuánto hay de un objeto en su red y da señal según una cantidad. */
public final class MonitorType implements DeviceType, Fronted {
    /** ABOVE: con esa cantidad o más; BELOW: con menos. */
    public enum Signal { OFF, ABOVE, BELOW }

    public static final long MAX = 1_000_000_000_000L;
    private static final String ITEM = "monitor_item";
    private static final String SIGNAL = "monitor_signal";
    private static final String AT = "monitor_at";
    private static final int POWER = 15;

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final BiFunction<Device, String, OptionalLong> count;
    private final ZoneWorld world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Consumer<Device> changed;
    /** Lo último que contó cada uno. No se guarda. */
    private final Map<DeviceView, Long> seen = new WeakHashMap<>();

    /**
     * @param count   cuánto hay de una marca ({@link Samples}) en la red de un monitor; vacío si aún no se sabe
     * @param changed su frente cambió
     */
    public MonitorType(BlockDef def, Supplier<BlockLook> look, BiFunction<Device, String, OptionalLong> count, ZoneWorld world,
                       Supplier<RecipeItems> items, Stacks stacks, Consumer<Device> changed) {
        this.def = def;
        this.look = look;
        this.count = count;
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        this.changed = changed;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    /** Como el detector: el único bloque que guarda la potencia que se le ponga. */
    @Override public Material carrier() { return Material.TARGET; }
    @Override public int tickInterval() { return 20; }
    @Override public boolean essential() { return false; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public LimitGroup limitGroup() { return LimitGroup.STORAGE; }

    // --- Lo que se elige ---

    private static String sample(DeviceView d) { return Samples.read(d, ITEM, 1).getFirst(); }

    /** Qué mira; vacío si no se eligió. */
    public ItemStack what(DeviceView d) { return Samples.icon(sample(d), items.get(), stacks); }

    /** Lo elige sin gastarlo; con uno vacío, deja de mirar. Falso si sus datos no caben. */
    public boolean pick(Device d, ItemStack s) {
        String now = stacks.empty(s) ? null : Samples.of(s, items.get(), stacks);
        if (!Samples.write(d, ITEM, Collections.singletonList(now))) return false;
        seen.remove(d);
        signal(d, false); // lo que se contó de lo de antes ya no vale
        look(d);
        changed.accept(d);
        return true;
    }

    public static Signal signal(DeviceView d) {
        String s = d.data(SIGNAL);
        for (Signal x : Signal.values()) if (x.name().toLowerCase(Locale.ROOT).equals(s)) return x;
        return Signal.OFF;
    }

    /** Apagada, por encima, por debajo y otra vez apagada. */
    public void cycle(Device d, int step) {
        Signal next = Signal.values()[Math.floorMod(signal(d).ordinal() + step, Signal.values().length)];
        d.data(SIGNAL, next == Signal.OFF ? null : next.name().toLowerCase(Locale.ROOT));
        look(d);
    }

    public static long at(DeviceView d) {
        try {
            return Math.clamp(Long.parseLong(String.valueOf(d.data(AT))), 1, MAX);
        } catch (NumberFormatException e) { // sin elegir, o tocada a mano
            return 1;
        }
    }

    public void at(Device d, long n) {
        d.data(AT, String.valueOf(Math.clamp(n, 1, MAX)));
        look(d);
    }

    // --- Lo que hace ---

    @Override public void tick(DeviceView d, long elapsed) { look((Device) d); } // la base crea todos los dispositivos

    private void look(Device d) {
        String sample = sample(d);
        OptionalLong n = sample == null ? OptionalLong.empty() : count.apply(d, sample);
        if (n.isPresent()) {
            Long was = seen.put(d, n.getAsLong());
            if (was == null || was != n.getAsLong()) changed.accept(d);
        }
        Signal s = signal(d);
        if (sample == null || s == Signal.OFF) signal(d, false);
        else if (n.isPresent()) signal(d, n.getAsLong() >= at(d) == (s == Signal.ABOVE));
        else signal(d, d.state() == DeviceState.ON); // no se sabe: se queda la última
    }

    private void signal(Device d, boolean on) {
        power(d, on ? POWER : 0);
        DeviceState next = on ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }

    private void power(Device d, int level) {
        if (world.power(d.pos) != level) world.power(d.pos, level);
    }

    /** Quita la señal: al pausarlo ya no se tickea y se quedaría dada. */
    public void silence(Device d) { power(d, 0); }

    // --- Su frente ---

    @Override public int panels(Device d) { return 1; }
    @Override public ItemStack shown(Device d, int panel) { return what(d); }
    @Override public long number(Device d, int panel) { return seen.getOrDefault(d, -1L); }
}
