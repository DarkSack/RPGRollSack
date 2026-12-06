package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.math.SafeMath;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Generador que quema los ítems de su inventario (tipo {@code generator_fuel} de blocks/: {@code fuels} dice qué ítems
 * y cuántos ticks dura cada uno). El de lava lo extiende. Los ticks de quemado que quedan viven en
 * {@code data["burn"]}; un ítem solo se consume cuando el quemado llega a 0 y el búfer admite al menos un tick.
 */
public class FuelGenerator implements DeviceType {
    static final String BURN = "burn";
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;
    private final long rate;
    private final Map<Material, Long> fuels = new EnumMap<>(Material.class);

    /** El búfer y la transferencia de su nivel; {@code re-per-tick} y {@code fuels} del archivo. */
    public FuelGenerator(BlockDef def, EnergyConfig config, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = config.tier(def.tier());
        this.def = def;
        this.look = look;
        this.spec = new EnergySpec(t.capacity(), 0, t.transfer(), EnergyRole.PRODUCER, 0);
        this.rate = def.numbers().get("re-per-tick");
        def.fuels().forEach((m, ticks) -> fuels.put(Material.getMaterial(m), ticks)); // BlockFile ya comprobó el nombre
    }

    /** Ticks de quemado que da este ítem; 0 si no es combustible. */
    long burnTicks(Material m) { return fuels.getOrDefault(m, 0L); }

    /** Ticks de quemado de su depósito, cuando no queda ningún ítem; los quita de él. */
    long drink(DeviceView d) { return 0; }

    /** Lo que sobra al consumir el ítem (el cubo vacío de la lava); null si nada. */
    Material leftover(Material m) { return null; }

    /** Crea la pila sobrante; las pruebas la sustituyen porque sin servidor no se crean ItemStack. */
    ItemStack stackOf(Material m) { return new ItemStack(m); }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public int inventorySize() { return 9; }
    @Override public int tickInterval() { return 20; }
    @Override public EnergySpec energy() { return spec; }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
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
