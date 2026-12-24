package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Gear;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.world.BlockActions.Action;
import com.sack.rpgroll.utilities.world.BlockActions.Cost;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** El usuario mecánico: usa en el bloque de delante la primera de sus cosas que haga algo ahí ({@link BlockActions}). */
public final class UserWork extends FrontWork {
    private static final String UNBREAKING = "minecraft:unbreaking";
    /** Lo que espera con un bloque en el que el polvo de hueso no hizo nada: no hay forma de saberlo sin probar. */
    private static final int BARREN = 200;

    private final BlockDef def;
    private final WorldSpec spec;
    private final FrontWorld world;
    private final Predicate<BlockPos> device;
    private final Supplier<RecipeItems> items;
    private final Gear gear;
    private final Stacks stacks;
    private final DoubleSupplier random;
    private final Map<DeviceView, Barren> barren = new WeakHashMap<>();

    private record Barren(BlockPos at, String material, long until) { }

    private record Use(int slot, Action action) { }

    /**
     * @param device si ahí hay un dispositivo: los nuestros son de cobre encerado
     * @param random en [0, 1): la suerte de Irrompibilidad
     */
    public UserWork(BlockDef def, FrontWorld world, Predicate<BlockPos> device, Supplier<RecipeItems> items, Gear gear, Stacks stacks,
                    DoubleSupplier random) {
        super(world);
        this.def = def;
        this.spec = def.world();
        this.world = world;
        this.device = device;
        this.items = items;
        this.gear = gear;
        this.stacks = stacks;
        this.random = random;
    }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        String type = item.getType().name();
        if (!BlockActions.useful(type, spec.actions())) return false;
        return BlockActions.tool(type) ? spec.foreignItems() || !gear.foreign(item) : type.equals(items.get().keyOf(item));
    }

    @Override protected boolean allowed(DeviceView d, BlockPos at) { return world.mayBreak(d.owner(), at); }

    /** Lo primero que haga algo en ese bloque; null si nada. */
    private Use use(DeviceView d, BlockPos at, String block) {
        boolean air = world.airAbove(at);
        int honey = world.honey(at);
        Barren b = barren.get(d);
        boolean dry = b != null && b.at().equals(at) && b.material().equals(block) && world.now() < b.until();
        for (int i = 0; i < def.inputs(); i++) {
            ItemStack s = d.items().get(i);
            if (stacks.empty(s) || worn(s)) continue;
            Action a = BlockActions.find(s.getType().name(), block, air, honey, m -> Material.getMaterial(m) != null, spec.actions());
            if (a != null && !(dry && a.name().equals("bone_meal"))) return new Use(i, a);
        }
        return null;
    }

    /** A un uso de romperse. */
    private boolean worn(ItemStack s) {
        int max = gear.maxDamage(s);
        return max > 0 && gear.damage(s) + 1 >= max;
    }

    @Override protected Step work(DeviceView d, BlockPos at) {
        if (device.test(at)) return Step.wait(DeviceState.NO_INPUT);
        String block = world.material(at);
        Use use = use(d, at, block);
        if (use == null) return Step.wait(DeviceState.NO_INPUT);
        Action a = use.action();
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        List<ItemStack> extra = a.extra() == null ? List.of() : items.get().outputs(new Part(a.extra(), a.extraAmount()));
        int end = MachineType.OUTPUT + def.outputs();
        if (!inv.insertAll(extra, MachineType.OUTPUT, end, true)) return Step.wait(DeviceState.OUTPUT_FULL);
        return Step.of(new Plan(a.name() + ":" + block, spec.ticks(), spec.energy(), () -> {
            if (!ask(d, at)) return false;
            if (a.name().equals("bone_meal")) {
                if (!world.boneMeal(at)) {
                    barren.put(d, new Barren(at, block, world.now() + BARREN));
                    return false;
                }
            } else if (!(a.to() == null ? world.emptyHive(d.owner(), at) : world.change(d.owner(), at, a.to()))) {
                refused(d, at);
                return false;
            }
            inv.insertAll(extra, MachineType.OUTPUT, end, false);
            if (a.cost() == Cost.ITEM) inv.extract(use.slot(), 1, false);
            else wear(inv, use.slot());
            return true;
        }));
    }

    /** Un uso, como en la mano: Irrompibilidad lo perdona a veces y lo que no se gasta no se gasta. */
    private void wear(DeviceInventory inv, int slot) {
        ItemStack tool = inv.get(slot);
        if (gear.maxDamage(tool) <= 0 || random.getAsDouble() * (gear.enchants(tool).getOrDefault(UNBREAKING, 0) + 1) >= 1) return;
        inv.extract(slot, tool.getAmount(), false);
        inv.insertAll(List.of(gear.withDamage(tool, gear.damage(tool) + 1)), slot, slot + 1, false); // el hueco que acaba de dejar
    }
}
