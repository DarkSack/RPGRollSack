package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Unlock;
import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.util.List;

/** Los desafíos y las recetas abiertas, sacados de lo que el cocinero ya ha hecho: no hay nada que guardar ni que se quede viejo. */
public record Unlocks(ContentRegistry content, ChefRules rules) {

    /** Lo que lleva de ese desafío; puede pasar de lo que pide. */
    public int progress(Challenge challenge, Chef chef) {
        if (challenge.dish() != null) {
            return chef.dish(challenge.dish()).cooked();
        }
        int best = challenge.quality() == null ? 0 : challenge.quality().ordinal();
        return (int) chef.dishes.entrySet().stream().filter(e -> e.getValue().best() >= best)
                .filter(e -> content.item(e.getKey()).map(CookItem::kind).filter(k -> k.edible()).isPresent()).count();
    }

    public boolean done(Challenge challenge, Chef chef) {
        return progress(challenge, chef) >= challenge.count();
    }

    public List<Challenge> done(Chef chef) {
        return content.challenges().stream().filter(c -> done(c, chef)).toList();
    }

    /** @param tried si ya probó el plato */
    public boolean open(Recipe recipe, Chef chef, boolean tried) {
        return !rules.locks() || recipe.unlock() == null || tried || chef.learned.contains(recipe.id())
                || chef.dish(recipe.output().id()).cooked() > 0 || meets(recipe.unlock(), chef);
    }

    private boolean meets(Unlock unlock, Chef chef) {
        return rules.level(chef.xp) >= unlock.level() && (unlock.dish() == null || chef.dish(unlock.dish()).cooked() > 0)
                && content.challenge(unlock.challenge()).filter(c -> !done(c, chef)).isEmpty();
    }
}
