package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** El pescador: con agua bastante delante, saca algo de su lista. */
public final class FisherWork extends FrontWork {
    /** Cada cuánto vuelve a contar el agua. */
    private static final int RECOUNT = 200;

    private final WorldSpec spec;
    private final int end;
    private final FrontWorld world;
    private final Supplier<RecipeItems> items;
    private final DoubleSupplier random;
    private final Map<DeviceView, Water> counted = new WeakHashMap<>();

    private record Water(BlockPos at, boolean enough, long until) { }

    /** @param random en [0, 1) */
    public FisherWork(BlockDef def, FrontWorld world, Supplier<RecipeItems> items, DoubleSupplier random) {
        super(world);
        this.spec = def.world();
        this.end = MachineType.OUTPUT + def.outputs();
        this.world = world;
        this.items = items;
        this.random = random;
    }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) { return false; }

    @Override protected boolean allowed(DeviceView d, BlockPos at) { return world.mayBreak(d.owner(), at); }

    @Override protected Step work(DeviceView d, BlockPos at) {
        Water w = counted.get(d);
        if (w == null || !w.at().equals(at) || world.now() >= w.until()) {
            boolean enough = WaterBody.count(at, spec.minWater(), p -> world.loaded(p) && world.water(p)) >= spec.minWater();
            w = new Water(at, enough, world.now() + RECOUNT);
            counted.put(d, w);
        }
        if (!w.enough()) return Step.wait(DeviceState.NO_INPUT);
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        boolean room = false; // no se sabe qué saldrá: hace falta un hueco
        for (int i = MachineType.OUTPUT; i < end && !room; i++) room = inv.get(i).getAmount() == 0;
        if (!room) return Step.wait(DeviceState.OUTPUT_FULL);
        return Step.of(new Plan("fish", spec.ticks(), spec.energy(), () -> ask(d, at) && inv.insertAll(
                items.get().outputs(new Part(spec.loot().draw(random.getAsDouble(), random.getAsDouble()), 1)),
                MachineType.OUTPUT, end, false)));
    }
}
