package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.ZoneWorld.Loose;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/** El recolector de objetos: coge las pilas sueltas de su zona, enteras, y deja lo que es de alguien o de otro plugin. */
public final class ItemCollector implements ZoneWork {
    private static final String FILTER = "filter";
    private static final String MODE = "filter_mode";
    private static final String EXCEPT = "except";
    public static final int MARKS = 9;
    /** Lo que otro jugador acaba de soltar se respeta este rato, en ticks. */
    private static final int THROWN = 200;

    private final int radius;
    private final int end;
    private final ZoneWorld world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Permits permits;

    public ItemCollector(BlockDef def, ZoneWorld world, Supplier<RecipeItems> items, Stacks stacks) {
        this.radius = def.world().radius();
        this.end = MachineType.OUTPUT + def.outputs();
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        this.permits = new Permits(world);
    }

    /** Lo marcado; null = hueco. */
    public static List<String> marks(DeviceView d) {
        return Samples.read(d, FILTER, MARKS);
    }

    /** Marca un ítem o, con {@code item} vacío, borra la marca. Falso, sin cambiar nada, si ya no caben más datos. */
    public boolean mark(DeviceView d, int i, ItemStack item) {
        List<String> all = marks(d);
        all.set(i, stacks.empty(item) ? null : Samples.of(item, items.get(), stacks));
        return Samples.write(d, FILTER, all);
    }

    /** Si lo marcado es lo que deja, y no lo único que coge. */
    public static boolean except(DeviceView d) {
        return EXCEPT.equals(d.data(MODE));
    }

    public static void toggle(DeviceView d) {
        d.data(MODE, except(d) ? null : EXCEPT);
    }

    /** Si {@code owner} podría cogerlo y nadie más lo espera. */
    static boolean free(Loose l, UUID owner) {
        return l.delay() <= 0 && l.mobPickup() && !l.foreign() && (l.owner() == null || l.owner().equals(owner))
                && (l.thrower() == null || l.thrower().equals(owner) || l.age() >= THROWN);
    }

    @Override public Pass pass(DeviceView d, int max) {
        Device device = (Device) d; // la base crea todos los dispositivos
        DeviceInventory inv = device.inventory;
        if (full(inv)) return new Pass(0, DeviceState.OUTPUT_FULL);
        List<String> marks = marks(d);
        boolean any = marks.stream().anyMatch(Objects::nonNull);
        boolean except = except(d);
        Permits.Asking permit = permits.start(d);
        boolean tight = false;
        int done = 0;
        for (Loose l : world.items(device.pos, radius)) {
            if (done >= max) break;
            if (!free(l, d.owner()) || any && marked(marks, l.stack()) == except) continue;
            if (!inv.insertAll(List.of(l.stack()), MachineType.OUTPUT, end, true)) {
                tight = true;
                continue;
            }
            if (!permit.may(l.at())) continue;
            List<UUID> gone = world.take(l.id());
            if (gone.isEmpty()) continue;
            device.absorbed(gone);
            inv.insertAll(List.of(l.stack()), MachineType.OUTPUT, end, false);
            done++;
        }
        return new Pass(done, tight ? DeviceState.OUTPUT_FULL : permit.refused() ? DeviceState.LOCKED : DeviceState.NO_INPUT);
    }

    private boolean marked(List<String> marks, ItemStack s) {
        String key = items.get().keyOf(s);
        return marks.stream().anyMatch(m -> Samples.matches(m, s, key, stacks));
    }

    private boolean full(DeviceInventory inv) {
        for (int i = MachineType.OUTPUT; i < end; i++) {
            ItemStack s = inv.get(i);
            if (stacks.empty(s) || s.getAmount() < stacks.maxStack(s)) return false;
        }
        return true;
    }
}
