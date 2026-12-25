package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.ZoneWorld.Animal;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** El alimentador: empareja a los animales de su zona hasta un tope y hace crecer a las crías. */
public final class Feeder implements ZoneWork {
    /** Lo que espera entre dos bocados a la misma cría: sin esto se comería unas cuarenta unidades en un minuto. */
    private static final int BITE = 1200;
    /** A quien le falta menos, un bocado no le quita ni un segundo. */
    private static final int ALMOST = -200;

    private final WorldSpec spec;
    private final int inputs;
    private final ZoneWorld world;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Permits permits;
    private final Map<DeviceView, Map<UUID, Long>> fed = new WeakHashMap<>();

    public Feeder(BlockDef def, ZoneWorld world, Supplier<RecipeItems> items, Stacks stacks) {
        this.spec = def.world();
        this.inputs = def.inputs();
        this.world = world;
        this.items = items;
        this.stacks = stacks;
        this.permits = new Permits(world);
    }

    /** Solo comida de animales sin modificar, y nada que venga en un cubo: se perdería. */
    @Override public boolean accepts(DeviceView d, int slot, ItemStack item) {
        String key = items.get().keyOf(item);
        return key != null && Character.isUpperCase(key.charAt(0)) && !key.endsWith("_BUCKET") && world.food(key);
    }

    private static boolean baby(Animal a) { return a.age() < 0; }

    /** En celo o listo para estarlo. */
    private static boolean mate(Animal a) { return a.age() == 0 && !a.foreign(); }

    @Override public Pass pass(DeviceView d, int max) {
        List<Animal> all = world.animals(((Device) d).pos, spec.radius()); // la base crea todos los dispositivos
        Map<UUID, Long> bites = fed.computeIfAbsent(d, k -> new HashMap<>());
        bites.values().removeIf(until -> world.now() >= until);
        Map<String, Integer> mates = new HashMap<>();
        // De cada pareja en celo sale una cría: solo se juntan las que caben
        int room = 2 * (spec.maxAnimals() - all.size());
        for (Animal a : all) {
            if (!mate(a)) continue;
            mates.merge(a.species(), 1, Integer::sum);
            if (!a.ready()) room--;
        }
        // Los que faltan por ponerse en celo para que no quede ninguno suelto
        mates.replaceAll((species, n) -> n / 2 * 2);
        for (Animal a : all) if (mate(a) && !a.ready()) mates.merge(a.species(), -1, Integer::sum);
        Permits.Asking permit = permits.start(d);
        int done = 0;
        for (Animal a : all) {
            if (done >= max) break;
            boolean young = baby(a) && a.age() <= ALMOST && !bites.containsKey(a.id());
            boolean pairs = mate(a) && a.ready() && room > 0 && mates.get(a.species()) > 0;
            if (a.foreign() || !young && !pairs) continue;
            int slot = food(d, a);
            if (slot < 0 || !permit.may(a.at())) continue;
            if (young) {
                world.grow(a.id());
                bites.put(a.id(), world.now() + BITE);
            } else if (world.love(a.id(), d.owner())) {
                room--;
                mates.merge(a.species(), -1, Integer::sum);
            } else {
                continue;
            }
            d.items().extract(slot, 1, false);
            done++;
        }
        return new Pass(done, permit.refused() ? DeviceState.LOCKED : DeviceState.NO_INPUT);
    }

    /** La primera ranura con algo que coma ese animal, o -1. */
    private int food(DeviceView d, Animal a) {
        for (int i = 0; i < inputs; i++) {
            ItemStack s = d.items().get(i);
            if (!stacks.empty(s) && world.eats(a.id(), s)) return i;
        }
        return -1;
    }
}
