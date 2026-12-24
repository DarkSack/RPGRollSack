package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * El clasificador: manda cada ítem de sus entradas a la cara de salida que lo tiene marcado y, si no lo tiene ninguna o esa
 * no lo admite, a las de salida sin marcas. No tiene ranuras de salida.
 */
public final class SorterType implements WorkMachine {
    /** Las marcas, {@link #MARKS} por cara, en el orden de {@link Faces}. */
    public static final String SORT = "sort";
    public static final int MARKS = 8;
    private static final int FACES = 6;

    private final BlockDef def;
    private final EnergySpec energy;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final ItemPusher pusher;
    private final Supplier<BlockLook> look;

    public SorterType(BlockDef def, EnergyConfig energy, Supplier<RecipeItems> items, Stacks stacks, ItemPusher pusher,
                      Supplier<BlockLook> look) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.items = items;
        this.stacks = stacks;
        this.pusher = pusher;
        this.look = look;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public int inputSlots() { return def.inputs(); }
    @Override public int outputSlots() { return 0; }
    @Override public int tickInterval() { return 10; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public String model(DeviceState s) { return s == DeviceState.PROCESSING ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String menu() { return look.get().menu(); }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        return slot < def.inputs() || slot >= MachineType.UPGRADE && slot < MachineType.UPGRADE + MachineType.UPGRADES
                && Upgrades.serial(items.get().keyOf(item));
    }

    /** Las de una cara; null = hueco. */
    public static List<String> marks(DeviceView d, int face) {
        return Samples.read(d, SORT, FACES * MARKS).subList(face * MARKS, (face + 1) * MARKS);
    }

    /** Marca un ítem o, con {@code item} vacío, borra la marca. Falso, sin cambiar nada, si ya no caben más datos. */
    public boolean mark(DeviceView d, int face, int i, ItemStack item) {
        List<String> all = Samples.read(d, SORT, FACES * MARKS);
        all.set(face * MARKS + i, stacks.empty(item) ? null : Samples.of(item, items.get(), stacks));
        return Samples.write(d, SORT, all);
    }

    @Override public void tick(DeviceView d, long elapsed) {
        boolean[][] marked = new boolean[FACES][def.inputs()];
        boolean[] rest = new boolean[FACES];
        boolean any = false;
        for (int slot = 0; slot < def.inputs(); slot++) any |= !stacks.empty(d.items().get(slot));
        DeviceState next = DeviceState.NO_INPUT;
        if (any) {
            read(d, marked, rest);
            Upgrades up = upgrades(d);
            long cost = up.perTick(def.work().energy(), 1);
            long stored = EnergySpec.stored(d);
            int max = Math.clamp(cost == 0 ? Long.MAX_VALUE : stored / cost, 0, up.faster(def.work().rate()));
            int moved = 0;
            if (max > 0) {
                moved = pusher.push(d, (face, slot) -> slot < def.inputs() && marked[face][slot], max);
                if (moved < max) moved += pusher.push(d, (face, slot) -> slot < def.inputs() && rest[face], max - moved);
            }
            if (moved > 0) EnergySpec.setStored(d, stored - moved * cost);
            next = moved > 0 ? DeviceState.PROCESSING : max == 0 ? DeviceState.NO_ENERGY : DeviceState.OUTPUT_FULL;
        }
        if (d.state() != next) d.setState(next);
    }

    /** Qué ranuras tiene marcadas cada cara y cuáles no tienen marcas: la cara de «resto». */
    private void read(DeviceView d, boolean[][] marked, boolean[] rest) {
        List<String> all = Samples.read(d, SORT, FACES * MARKS);
        for (int face = 0; face < FACES; face++) {
            rest[face] = all.subList(face * MARKS, (face + 1) * MARKS).stream().allMatch(Objects::isNull);
        }
        for (int slot = 0; slot < def.inputs(); slot++) {
            ItemStack s = d.items().get(slot);
            if (stacks.empty(s)) continue;
            String key = items.get().keyOf(s);
            for (int i = 0; i < all.size(); i++) {
                if (Samples.matches(all.get(i), s, key, stacks)) marked[i / MARKS][slot] = true;
            }
        }
    }

    private Upgrades upgrades(DeviceView d) {
        List<String> ids = new ArrayList<>();
        for (int i = MachineType.UPGRADE; i < MachineType.UPGRADE + MachineType.UPGRADES; i++) ids.add(items.get().keyOf(d.items().get(i)));
        return Upgrades.of(ids);
    }
}
