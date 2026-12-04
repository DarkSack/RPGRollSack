package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/** Lo común de los dispositivos con un solo depósito: las dos ranuras de cubo y el filtro de fluidos. */
public abstract class OneTankType implements DeviceType {
    public static final int BUCKET_IN = 0;
    public static final int BUCKET_OUT = 1;

    private final List<TankSpec> tanks;
    private final Supplier<FluidsConfig> fluids;
    private final Supplier<RecipeItems> items;

    /** @param fluids los de fluids.yml; se piden en cada uso, como {@code items} */
    protected OneTankType(TankSpec tank, Supplier<FluidsConfig> fluids, Supplier<RecipeItems> items) {
        this.tanks = List.of(tank);
        this.fluids = fluids;
        this.items = items;
    }

    /** El fondo de su menú, sin el prefijo del módulo. */
    public abstract String menu();

    @Override public int inventorySize() { return 9; }
    @Override public int tickInterval() { return 10; }
    @Override public List<TankSpec> tanks() { return tanks; }
    @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return fluids.get().get(fluid) != null; }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        return slot == BUCKET_IN && Buckets.accepts(d, item, fluids.get(), items.get());
    }

    protected FluidsConfig fluids() { return fluids.get(); }

    protected void buckets(DeviceView d) {
        Buckets.transfer(d, BUCKET_IN, BUCKET_OUT, fluids.get(), items.get());
    }
}
