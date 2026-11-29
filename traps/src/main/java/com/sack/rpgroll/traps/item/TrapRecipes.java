package com.sack.rpgroll.traps.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Recetas de las trampas colocables; solo si {@code players.recipes} está activo. */
public final class TrapRecipes implements Listener {

    private final Plugin plugin;
    private final TrapManager traps;
    private final LangManager lang;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public TrapRecipes(Plugin plugin, TrapManager traps, LangManager lang) {
        this.plugin = plugin;
        this.traps = traps;
        this.lang = lang;
    }

    public void registerAll() {

        if (!plugin.getConfig().getBoolean("players.recipes", true)) {
            return;
        }

        for (String id : TrapItemConfig.placeableIds()) {

            TrapDefinition def = traps.get(id).orElse(null);
            TrapItemConfig cfg = TrapItemConfig.of(id).orElse(null);

            if (def == null || cfg == null || cfg.recipeShape().isEmpty()) {
                continue;
            }

            try {
                NamespacedKey key = new NamespacedKey(TrapItem.NAMESPACE, "trap_" + id);
                ShapedRecipe recipe = new ShapedRecipe(key, TrapItem.create(plugin, def, lang, def.charges(), 1));
                recipe.shape(cfg.recipeShape().toArray(String[]::new));

                cfg.recipeKeys().forEach(recipe::setIngredient);

                Bukkit.addRecipe(recipe);
                registered.add(key);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("✘ Receta de la trampa '" + id + "' inválida: " + e.getMessage());
            }
        }
    }

    public void unregisterAll() {
        registered.forEach(Bukkit::removeRecipe);
        registered.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!registered.isEmpty()) {
            event.getPlayer().discoverRecipes(registered);
        }
    }
}
