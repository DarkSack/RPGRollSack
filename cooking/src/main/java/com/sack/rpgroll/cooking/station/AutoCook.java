package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Recipe;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Una tanda hecha por una máquina de otro módulo. Trae su utensilio, el mejor, y no hay cocinero que ponga puntos: con los mejores
 * ingredientes llega a Excelente y nunca pasa de ahí.
 */
public final class AutoCook {

    private AutoCook() {
    }

    /** Lo que sale de gastar {@code batch}, con su subproducto y los recipientes vacíos que deja. */
    public static List<ItemStack> results(Kitchen kitchen, Recipe recipe, List<ItemStack> batch) {
        StationEnv env = new StationEnv(kitchen, null, null, StationEnv.Deliveries.NONE);
        List<ItemStack> out = new ArrayList<>(env.outputs(recipe, batch, 1, 0));
        for (ItemStack item : batch) {
            ItemStack vessel = env.vesselOf(item);
            if (vessel != null) {
                out.add(vessel);
            }
        }
        return out;
    }
}
