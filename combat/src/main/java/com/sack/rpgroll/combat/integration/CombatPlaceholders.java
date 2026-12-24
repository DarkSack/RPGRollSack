package com.sack.rpgroll.combat.integration;

import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.weapon.WeaponResolver;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Marcadores de PlaceholderAPI: {@code %rpgrollcombat_family%}, {@code level}, {@code points} y {@code stamina} del arma de
 * la mano, y {@code level_<familia>}, {@code xp_<familia>} y {@code points_<familia>}.
 */
public final class CombatPlaceholders extends PlaceholderExpansion {

    private final Plugin plugin;
    private final CombatEngine engine;
    private final WeaponResolver resolver;
    private final Predicate<String> known;

    /** @param known si existe una familia con ese id */
    public CombatPlaceholders(Plugin plugin, CombatEngine engine, WeaponResolver resolver, Predicate<String> known) {
        this.plugin = plugin;
        this.engine = engine;
        this.resolver = resolver;
        this.known = known;
    }

    @Override
    public String getIdentifier() {
        return "rpgrollcombat";
    }

    @Override
    public String getAuthor() {
        return "Sack";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    /** Vacío sin arma de Combat en la mano; null (el marcador sale tal cual) si no existe. */
    @Override
    public String onPlaceholderRequest(Player player, String params) {

        if (player == null) {
            return "";
        }
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("stamina")) {
            double left = engine.stamina().value(player);
            return left == Double.MAX_VALUE ? "" : String.valueOf(Math.round(left)); // sin fuente de stamina
        }
        int at = key.indexOf('_');
        if (at > 0) {
            String family = key.substring(at + 1);
            return known.test(family) ? value(player, key.substring(0, at), family) : null;
        }
        Moveset held = resolver.held(player).map(w -> w.family()).orElse(null);
        if (key.equals("family")) {
            return held == null ? "" : held.displayName();
        }
        return held == null && (key.equals("level") || key.equals("points") || key.equals("xp")) ? ""
                : held == null ? null : value(player, key, held.id());
    }

    private String value(Player player, String what, String family) {
        MasteryService mastery = engine.mastery();
        if (!mastery.settings().enabled()) {
            return "";
        }
        return switch (what) {
            case "level" -> String.valueOf(mastery.level(player, family));
            case "xp" -> String.valueOf(Math.round(mastery.xp(player, family)));
            case "points" -> String.valueOf(mastery.freePoints(player, family));
            default -> null;
        };
    }
}
