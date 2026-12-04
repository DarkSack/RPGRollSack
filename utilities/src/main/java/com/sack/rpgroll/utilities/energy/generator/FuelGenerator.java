package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.math.SafeMath;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Base de los generadores T1 que queman ítems de su inventario. Los ticks de quemado que quedan viven en
 * {@code data["burn"]}; un ítem solo se consume cuando el quemado llega a 0 y el búfer admite al menos un tick.
 */
abstract class FuelGenerator implements DeviceType {
    static final String BURN = "burn";
    private final EnergySpec spec;
    private final long rate;

    FuelGenerator(EnergyConfig config, long rate) {
        EnergyConfig.Tier t = config.tier(1);
        this.spec = new EnergySpec(t.capacity(), 0, t.transfer(), EnergyRole.PRODUCER, 0);
        this.rate = rate;
    }

    /** Ticks de quemado que da este ítem; 0 si no es combustible. */
    abstract long burnTicks(Material m);

    /** Ticks de quemado de su depósito, cuando no queda ningún ítem; los quita de él. */
    long drink(DeviceView d) { return 0; }

    /** Lo que sobra al consumir el ítem (el cubo vacío de la lava); null si nada. */
    Material leftover(Material m) { return null; }

    /** Crea la pila sobrante; las pruebas la sustituyen porque sin servidor no se crean ItemStack. */
    ItemStack stackOf(Material m) { return new ItemStack(m); }

    @Override public int tier() { return 1; }
    @Override public int inventorySize() { return 9; }
    @Override public int tickInterval() { return 20; }
    @Override public EnergySpec energy() { return spec; }
    @Override public String model(DeviceState s) {
        return s == DeviceState.ON ? "rpgroll_utilities:" + id() + "_on" : null;
    }
    @Override public boolean accepts(ItemStack item) { return plain(item) && burnTicks(item.getType()) > 0; }

    /** Un ítem personalizado (con claves PDC) con material de combustible no quema. */
    static boolean plain(ItemStack item) {
        var pdc = item.getPersistentDataContainer();
        return pdc == null || pdc.getKeys().isEmpty();
    }

    @Override
    public void tick(DeviceView d, long elapsed) {
        long stored = EnergySpec.stored(d);
        long space = SafeMath.sub(spec.capacity(), stored);
        long burn = parse(d.data(BURN));
        long left = elapsed;
        long produced = 0;
        while (left > 0 && space >= rate) {
            if (burn <= 0 && (burn = consume(d)) <= 0 && (burn = drink(d)) <= 0) {
                burn = 0;
                break;
            }
            long n = Math.min(left, Math.min(burn, space / rate));
            long gain = SafeMath.mul(n, rate);
            produced = SafeMath.add(produced, gain);
            space = SafeMath.sub(space, gain);
            burn -= n;
            left -= n;
        }
        if (produced > 0) EnergySpec.setStored(d, SafeMath.add(stored, produced));
        if (parse(d.data(BURN)) != burn) d.data(BURN, Long.toString(burn));
        DeviceState next = produced > 0 ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }

    /** Quita un combustible de la primera ranura que lo tenga y devuelve sus ticks; 0 si no hay. */
    private long consume(DeviceView d) {
        var items = d.items();
        for (int i = 0; i < items.size(); i++) {
            ItemStack there = items.get(i);
            Material m = there.getType();
            long ticks = plain(there) ? burnTicks(m) : 0;
            if (ticks > 0) {
                ItemStack taken = items.extract(i, 1, false);
                if (taken.getAmount() <= 0) continue;
                Material rest = leftover(m);
                if (rest != null && items.insertInternal(stackOf(rest), false) <= 0) {
                    items.insertInternal(taken, false); // sin sitio para el sobrante: se devuelve, nada se pierde
                    return 0;
                }
                d.markDirty();
                return ticks;
            }
        }
        return 0;
    }

    private static long parse(String s) {
        try {
            return s == null ? 0 : Math.max(0, Long.parseLong(s));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
