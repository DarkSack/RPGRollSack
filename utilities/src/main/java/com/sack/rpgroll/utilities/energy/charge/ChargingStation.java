package com.sack.rpgroll.utilities.energy.charge;

import com.sack.rpgroll.utilities.api.ChargeableItems;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.math.SafeMath;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Estación de carga T1: mueve hasta la transferencia del nivel (RE/t) entre su búfer y el ítem cargable de la ranura
 * 0; las demás ranuras no admiten nada. En modo FILL llena el ítem y en la red es CONSUMER; en DRAIN lo vacía y es
 * PRODUCER. El modo vive en {@code data["mode"]} (sin valor, FILL). Un ítem cuya reserva aún no está en caché se salta
 * hasta que llegue.
 */
public final class ChargingStation implements DeviceType {
    public static final String MODE = "mode";
    private static final String FILL = "FILL";
    private static final String DRAIN = "DRAIN";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;
    private final ChargeableItems charge;
    private final BiFunction<ItemStack, Long, ItemStack> relore;
    private final Consumer<Device> roleChanged;

    /**
     * {@code relore} devuelve el ítem con la lore de la carga dada; {@code roleChanged} se llama al cambiar de modo
     * para que la red vea el rol nuevo.
     */
    public ChargingStation(BlockDef def, EnergyConfig c, Supplier<BlockLook> look, ChargeableItems charge,
            BiFunction<ItemStack, Long, ItemStack> relore, Consumer<Device> roleChanged) {
        EnergyConfig.Tier t = c.tier(def.tier());
        long transfer = def.numbers().getOrDefault("transfer", t.transfer());
        this.def = def;
        this.look = look;
        this.spec = new EnergySpec(def.numbers().getOrDefault("capacity", t.capacity()), transfer, transfer,
                EnergyRole.CONSUMER, 0);
        this.charge = charge;
        this.relore = relore;
        this.roleChanged = roleChanged;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public int inventorySize() { return 9; }
    @Override public int tickInterval() { return 20; }
    @Override public EnergySpec energy() { return spec; }
    @Override public EnergyRole energyRole(DeviceView d) { return draining(d) ? EnergyRole.PRODUCER : EnergyRole.CONSUMER; }
    @Override public boolean accepts(ItemStack item) { return charge.idOf(item).isPresent(); }
    @Override public boolean accepts(int slot, ItemStack item) { return slot == 0 && accepts(item); }

    public static boolean draining(DeviceView d) {
        return DRAIN.equals(d.data(MODE));
    }

    /** El botón del menú: pasa de FILL a DRAIN o al revés. */
    public void toggleMode(Device d) {
        d.data(MODE, draining(d) ? FILL : DRAIN);
        roleChanged.accept(d);
    }

    @Override
    public void tick(DeviceView d, long elapsed) {
        Optional<UUID> id = charge.idOf(d.items().get(0));
        if (id.isEmpty()) return;
        long stored = EnergySpec.stored(d);
        long rate = SafeMath.mul(spec.maxIn(), elapsed);
        boolean drain = draining(d);
        long moved = drain
                ? charge.extract(id.get(), SafeMath.transfer(rate, SafeMath.sub(spec.capacity(), stored), rate), false)
                : charge.insert(id.get(), SafeMath.transfer(stored, rate, rate), false);
        if (moved <= 0) return;
        EnergySpec.setStored(d, drain ? SafeMath.add(stored, moved) : SafeMath.sub(stored, moved));
        // Por ItemHandler, no tocando la pila: así el inventario sabe que cambió y se guarda con la lore nueva.
        ItemStack item = d.items().extract(0, 1, false);
        d.items().insertInternal(relore.apply(item, charge.cachedStored(id.get())), false);
    }
}
