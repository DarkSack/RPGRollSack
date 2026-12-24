package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;

import java.util.function.Supplier;

/** El colocador: pone en el hueco de delante el primer bloque de su inventario que quepa ahí. */
public final class PlacerWork extends FrontWork {
    private final WorldSpec spec;
    private final int inputs;
    private final FrontWorld world;
    private final Supplier<RecipeItems> items;

    public PlacerWork(BlockDef def, FrontWorld world, Supplier<RecipeItems> items) {
        super(world);
        this.spec = def.world();
        this.inputs = def.inputs();
        this.world = world;
        this.items = items;
    }

    /** Solo bloques del juego sin modificar: uno con nombre lo perdería al ponerlo. */
    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        String key = items.get().keyOf(item);
        return key != null && Character.isUpperCase(key.charAt(0)) && world.placeable(key) && !spec.deny().contains(key);
    }

    @Override protected boolean allowed(DeviceView d, BlockPos at) {
        int slot = first(d, at);
        return slot >= 0 && world.mayPlace(d.owner(), at, d.items().get(slot));
    }

    /** La primera ranura con un bloque que quepa en {@code at}, o -1. */
    private int first(DeviceView d, BlockPos at) {
        for (int i = 0; i < inputs; i++) {
            ItemStack s = d.items().get(i);
            if (accepts(d, i, s) && world.fits(at, s.getType().name())) return i;
        }
        return -1;
    }

    @Override protected Step work(DeviceView d, BlockPos at) {
        boolean any = false;
        for (int i = 0; i < inputs && !any; i++) any = d.items().get(i).getAmount() > 0;
        if (!any) return Step.wait(DeviceState.NO_INPUT);
        int slot = first(d, at);
        if (slot < 0) return Step.wait(DeviceState.OUTPUT_FULL);
        ItemStack one = d.items().extract(slot, 1, true);
        return Step.of(new Plan("place:" + one.getType().name(), spec.ticks(), spec.energy(), () -> {
            if (!ask(d, at)) return false;
            if (!world.place(d.owner(), at, ((Device) d).pos, one)) {
                refused(d, at);
                return false;
            }
            d.items().extract(slot, 1, false);
            return true;
        }));
    }
}
