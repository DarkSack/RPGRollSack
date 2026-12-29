package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Recipe;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Los cocineros, vistos desde una estación. */
public interface Cooks {

    /** Si ya sabe hacerla. */
    boolean knows(Player player, Recipe recipe);

    QualityMath.Skill skill(Player player, Recipe recipe);

    Hand hand(Player player, Recipe recipe);

    /**
     * Acabó una tanda.
     *
     * @param by   quien la encargó, esté o no
     * @param made lo que salió
     */
    void finished(UUID by, Recipe recipe, ItemStack made, Hand hand);
}
