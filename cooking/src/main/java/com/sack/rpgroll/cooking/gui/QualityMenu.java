package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.station.QualityMath;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** De dónde sale la calidad de un plato y cómo subirla. */
public final class QualityMenu extends CookingMenu {

    static final String ID = "quality";
    static final int DISH = 4;
    static final int INGREDIENTS = 10;
    static final int LEVEL = 12;
    static final int TOOL = 14;
    static final int MASTERY = 16;
    static final int BACK = 22;

    private final Station station;
    private final Recipe recipe;

    QualityMenu(Player player, CookingServices s, Station station, Recipe recipe) {
        super(player, s, ID, s.lang().component("quality.title"), 3);
        this.station = station;
        this.recipe = recipe;
    }

    /** «Saldrá Buena», o entre dos si depende de la suerte. */
    static Component expected(CookingMenu menu, QualityMath.Guess guess) {
        return guess.worst() == guess.best() ? menu.text("quality.expected", "quality", guess.best())
                : menu.text("quality.expected_between", "low", guess.worst(), "high", guess.best());
    }

    @Override
    public void build() {
        clear();
        button(BACK, Material.BARRIER, "general.back");
        QualityMath.Guess guess = s.stations().guess(player, station, recipe).orElse(null);
        List<Component> lore = new ArrayList<>();
        if (guess == null) {
            lore.add(text("station.not_enough"));
        } else {
            lore.add(expected(this, guess));
            if (guess.skill().extra() > 0) {
                lore.add(text("quality.specialty", "points", Math.round(guess.skill().extra())));
            }
        }
        lore.add(text("quality.luck", "points", Math.round(QualityMath.LUCK)));
        Arrays.stream(Quality.values()).skip(1).forEach(q -> lore.add(text("quality.scale", "quality", q, "from", q.from)));
        setItem(DISH, MenuIcons.withLore(dish(recipe), lore));
        if (guess != null) {
            part(INGREDIENTS, Material.WHEAT, "quality.ingredients", guess.ingredients() * QualityMath.INGREDIENTS / 100, QualityMath.INGREDIENTS,
                    "quality.ingredients_about");
            part(LEVEL, Material.EXPERIENCE_BOTTLE, "quality.level", guess.skill().level() * QualityMath.LEVEL, QualityMath.LEVEL, "quality.level_about");
            part(TOOL, Material.IRON_SWORD, "quality.tool", guess.tool() * QualityMath.TOOL, QualityMath.TOOL,
                    recipe.utensil() == null ? "quality.no_tool" : "quality.tool_about");
            part(MASTERY, Material.GOLD_INGOT, "quality.mastery", guess.skill().rank() * QualityMath.MASTERY, QualityMath.MASTERY,
                    "quality.mastery_about");
        }
    }

    private void part(int slot, Material icon, String key, double points, int most, String about) {
        setItem(slot, MenuIcons.icon(icon, text(key), List.of(text("quality.points", "points", Math.round(points), "most", most), text(about))));
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new AmountMenu(player, s, station, recipe).open();
        }
    }
}
