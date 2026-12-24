package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.integration.ItemsBridge;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;

/** Los tres botones de un resultado o un coste (tipo, valor y cantidad), iguales en todos los editores. */
final class ResultFields {

    private ResultFields() {
    }

    /** Un id de ítem no es un material: al volver a MATERIAL se quedaba un resultado que no se podía fabricar. */
    static RecipeResult toggled(RecipeResult result) {
        if (result.type() == RecipeResultType.MATERIAL) {
            return new RecipeResult(RecipeResultType.ITEM_ID, result.value(), result.amount());
        }
        boolean material = Material.getMaterial(result.value()) != null;
        return new RecipeResult(RecipeResultType.MATERIAL, material ? result.value() : "PAPER", result.amount());
    }

    static RecipeResult amount(RecipeResult result, int step) {
        return new RecipeResult(result.type(), result.value(),
                Math.clamp(result.amount() + step, 1, ChatFormats.MAX_AMOUNT));
    }

    static void ask(ChatPromptManager prompts, Player player, String key, RecipeResult result,
            Consumer<RecipeResult> action) {
        MenuPrompts.ask(prompts, player, key, line -> value(line, result.type()),
                value -> action.accept(new RecipeResult(result.type(), value, result.amount())));
    }

    /** Con RPGRoll-Items en marcha, el id tiene que ser de un ítem suyo. */
    private static String value(String line, RecipeResultType type) {
        if (type == RecipeResultType.MATERIAL) {
            return ChatFormats.material(line, Material::isItem);
        }
        List<String> ids = ItemsBridge.itemIds();
        return ids.isEmpty() ? ChatFormats.text(line) : ChatFormats.known(line, ids::contains);
    }
}
