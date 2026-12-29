package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** El cocinero: su nivel, lo que le falta para el siguiente y lo que sabe hacer. */
public final class ProfileMenu extends CookingMenu {

    static final String ID = "profile";
    static final int LEVEL = 0;
    static final int BAR = 1;
    static final int RECIPES = 8;
    static final int MASTERY = 10;
    static final int SPECIALTY = 13;
    static final int CHALLENGES = 16;
    static final int BACK = 22;

    public ProfileMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("chef.title"), 3);
    }

    @Override
    public void build() {
        clear();
        button(MASTERY, Material.GOLD_INGOT, "chef.mastery", text("chef.mastery_about"));
        button(BACK, Material.BARRIER, "general.back");
        ChefRules rules = s.cooks().chefs().rules();
        Chef chef = s.cooks().chefs().chef(player.getUniqueId()).orElse(null);
        button(SPECIALTY, Material.CAKE, "chef.specialty", chef == null || chef.specialty == null ? text("chef.specialty_about", "level",
                rules.specialtyLevel()) : text("chef.current", "specialty", chef.specialty));
        if (chef == null) {
            button(CHALLENGES, Material.BELL, "chef.challenges");
            setItem(LEVEL, MenuIcons.icon(Material.BARRIER, text("chef.loading"), List.of(text("chef.loading_about"))));
            return;
        }
        button(CHALLENGES, Material.BELL, "chef.challenges", text("chef.progress", "count", s.cooks().chefs().unlocks().done(chef).size(), "total",
                s.content().challenges().size()));
        int level = rules.level(chef.xp);
        boolean top = level == ChefRules.MAX_LEVEL;
        long had = chef.xp - rules.total(level);
        long all = top ? 1 : rules.total(level + 1) - rules.total(level);
        Component name = text("chef.level", "level", level);
        List<Component> lore = List.of(top ? text("chef.top") : text("chef.xp", "xp", had, "next", all));
        setItem(LEVEL, MenuIcons.icon(Material.EXPERIENCE_BOTTLE, name, lore));
        int steps = NutritionMenu.steps(top ? 100 : had * 100.0 / all);
        for (int i = 0; i < NutritionMenu.PIECES; i++) {
            int quarters = NutritionMenu.piece(steps, i);
            setItem(BAR + i, CookingMenus.model(MenuIcons.icon(quarters == 0 ? Material.GRAY_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE,
                    name, lore), NutritionMenu.model(Nutrient.FAT, quarters)));
        }
        List<Recipe> dishes = s.content().recipes().stream().filter(r -> s.content().item(r.output()).filter(i -> i.kind().edible()).isPresent()).toList();
        setItem(RECIPES, MenuIcons.icon(Material.KNOWLEDGE_BOOK, text("chef.recipes", "count", dishes.stream().filter(r -> s.cooks().knows(player, r))
                .count(), "total", dishes.size()),
                List.of(text(rules.locks() ? "chef.recipes_about" : "chef.no_locks"))));
    }

    @Override
    void clicked(int slot) {
        switch (slot) {
            case MASTERY -> new MasteryMenu(player, s).open();
            case SPECIALTY -> new SpecialtyMenu(player, s).open();
            case CHALLENGES -> new ChallengesMenu(player, s).open();
            case BACK -> new HubMenu(player, s).open();
            default -> {
            }
        }
    }
}
