package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.machine.MachineType;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/** El minero: rompe el bloque de delante con su herramienta y guarda lo que suelta. */
public final class MinerWork extends FrontWork {
    private final WorldSpec spec;
    private final int end;
    private final FrontWorld world;
    private final Predicate<BlockPos> device;

    /** @param device si ahí hay un dispositivo: la rotura a nombre del dueño se lo llevaría */
    public MinerWork(BlockDef def, FrontWorld world, Predicate<BlockPos> device) {
        super(world);
        this.spec = def.world();
        this.end = MachineType.OUTPUT + def.outputs();
        this.world = world;
        this.device = device;
    }

    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) { return false; }

    @Override protected boolean allowed(DeviceView d, BlockPos at) { return world.mayBreak(d.owner(), at); }

    @Override protected Step work(DeviceView d, BlockPos at) {
        if (device.test(at) || world.kind(at, spec.tool()) != FrontWorld.Kind.BLOCK) return Step.wait(DeviceState.NO_INPUT);
        String material = world.material(at);
        if (spec.deny().contains(material)) return Step.wait(DeviceState.NO_INPUT);
        return Step.of(new Plan("mine:" + material, spec.ticks(), spec.energy(), () -> mine(d, at)));
    }

    private boolean mine(DeviceView d, BlockPos at) {
        DeviceInventory inv = (DeviceInventory) d.items(); // la base crea todos los dispositivos
        List<ItemStack> drops = world.drops(d.owner(), at, spec.tool());
        if (!inv.insertAll(drops, MachineType.OUTPUT, end, true) || !ask(d, at)) return false;
        FrontWorld.Broken broken = world.breakBlock(d.owner(), at, spec.tool());
        if (broken == null) {
            refused(d, at);
            return false;
        }
        if (broken.natural()) inv.insertAll(drops, MachineType.OUTPUT, end, false);
        List<ItemStack> left = broken.extra().stream()
                .filter(s -> !inv.insertAll(List.of(s), MachineType.OUTPUT, end, false)).toList();
        if (!left.isEmpty()) world.spill(at, left);
        return true;
    }
}
