package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Specialty;
import com.sack.rpgroll.cooking.station.Cooks;
import com.sack.rpgroll.cooking.station.Hand;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.cooking.station.QualityMath;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Lo que un cocinero pone en un pedido y lo que aprende de él.
 *
 * @param tried si ese jugador ya probó ese plato, por su id
 * @param told  a quién contarle cada tanda acabada
 */
public record ChefCooks(Supplier<Kitchen> kitchen, ChefService chefs, BiPredicate<Player, String> tried, RandomGenerator random,
        Told told) implements Cooks {

    /** Una tanda acabada. */
    public interface Told {
        void accept(UUID by, Recipe recipe, ItemStack made, boolean edible);
    }

    /** Puntos de calidad en lo de su especialidad. */
    public static final int SPECIALTY_POINTS = 5;
    private static final double SPECIALTY_XP = 0.25;
    private static final double MACHINE_XP = 0.25;
    private static final double APRON_XP = 0.15;
    /** Un quinto menos de tiempo. */
    private static final double GLOVES_SPEED = 1.25;

    /** El suyo, o el de un principiante si aún no ha cargado. */
    public Chef of(Player player) {
        return chefs.chef(player.getUniqueId()).orElseGet(Chef::new);
    }

    @Override
    public boolean knows(Player player, Recipe recipe) {
        return recipe.unlock() == null || chefs.unlocks().open(recipe, of(player), tried.test(player, recipe.output().id()));
    }

    @Override
    public QualityMath.Skill skill(Player player, Recipe recipe) {
        ChefRules rules = chefs.rules();
        Chef chef = of(player);
        return new QualityMath.Skill((rules.level(chef.xp) - 1.0) / (ChefRules.MAX_LEVEL - 1),
                (double) rules.rank(chef.dish(recipe.output().id()).cooked()) / ChefRules.RANKS, ownThing(chef, recipe) ? SPECIALTY_POINTS : 0);
    }

    private static boolean ownThing(Chef chef, Recipe recipe) {
        return chef.specialty != null && chef.specialty == recipe.specialty();
    }

    @Override
    public Hand hand(Player player, Recipe recipe) {
        boolean hot = recipe.heat() != Heat.NONE || recipe.station().burnsFuel();
        return new Hand(skill(player, recipe).points() + random.nextDouble(-QualityMath.LUCK, QualityMath.LUCK),
                hot && is(player.getInventory().getItemInOffHand(), ItemKind.GLOVES) ? GLOVES_SPEED : 1,
                1 + (ownThing(of(player), recipe) ? SPECIALTY_XP : 0)
                        + (is(player.getInventory().getChestplate(), ItemKind.APRON) ? APRON_XP : 0));
    }

    private boolean is(ItemStack item, ItemKind kind) {
        return CookingItems.id(item).flatMap(kitchen.get().content()::item).filter(i -> i.kind() == kind).isPresent();
    }

    /** Los puntos de calidad que pone al cosechar. */
    public double harvest(Player player) {
        return of(player).specialty == Specialty.FIELD ? SPECIALTY_POINTS : 0;
    }

    /** Lo que aprende el dueño de una máquina que acabó una tanda: la cuarta parte, y nada de maestría. Una preparación no enseña: un molino solo subiría a cualquiera de nivel. */
    public void automated(UUID owner, Recipe recipe) {
        if (edible(recipe)) {
            chefs.automated(owner, recipe.output().id(), kitchen.get().effort().steps(recipe.output()), MACHINE_XP);
        }
    }

    private boolean edible(Recipe recipe) {
        return kitchen.get().content().item(recipe.output()).map(CookItem::kind).filter(k -> k.edible()).isPresent();
    }

    @Override
    public void finished(UUID by, Recipe recipe, ItemStack made, Hand hand) {
        boolean edible = edible(recipe);
        chefs.cooked(by, recipe.output().id(), edible, kitchen.get().effort().steps(recipe.output()), Qualities.of(made).ordinal(), hand.xp());
        told.accept(by, recipe, made, edible);
    }
}
