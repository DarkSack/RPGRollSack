package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.station.Cooks;
import com.sack.rpgroll.cooking.station.Hand;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.QualityMath;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/** Lo que un cocinero pone en un pedido y lo que aprende de él. */
public record ChefCooks(Supplier<Kitchen> kitchen, Supplier<ChefService> chefs, RandomGenerator random) implements Cooks {

    @Override
    public Hand hand(Player player, Recipe recipe) {
        return new Hand(points(player, recipe) + random.nextDouble(-QualityMath.LUCK, QualityMath.LUCK), 1, 1);
    }

    /** Sin la suerte. Quien no ha cargado cocina como un principiante. */
    public double points(Player player, Recipe recipe) {
        ChefRules rules = chefs.get().rules();
        return chefs.get().chef(player.getUniqueId()).map(chef -> QualityMath.hand((rules.level(chef.xp) - 1.0) / (ChefRules.MAX_LEVEL - 1),
                (double) rules.rank(chef.dish(recipe.output().id()).cooked()) / ChefRules.RANKS)).orElse(0.0);
    }

    @Override
    public void finished(UUID by, Recipe recipe, ItemStack made, Hand hand) {
        boolean edible = kitchen.get().content().item(recipe.output()).map(CookItem::kind).filter(k -> k.edible()).isPresent();
        chefs.get().cooked(by, recipe.output().id(), edible, kitchen.get().effort().steps(recipe.output()), Qualities.of(made).ordinal(), hand.xp());
    }
}
