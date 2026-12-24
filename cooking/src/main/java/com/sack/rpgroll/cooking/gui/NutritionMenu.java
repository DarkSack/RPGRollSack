package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.nutrition.FoodEffect;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import com.sack.rpgroll.cooking.nutrition.Nutrients;
import com.sack.rpgroll.cooking.nutrition.NutritionRules;
import com.sack.rpgroll.cooking.nutrition.NutritionRules.Level;
import com.sack.rpgroll.cooking.nutrition.NutritionService;
import com.sack.rpgroll.cooking.nutrition.Profile;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Cómo va la dieta del jugador: una barra por nutriente y, a la derecha, lo que gana con ella. */
public final class NutritionMenu extends CookingMenu {

    static final String ID = "nutrition";
    /** Casillas de cada barra, tras el icono. */
    static final int PIECES = 6;
    static final int STATUS = 8;
    static final int STREAK = 17;
    static final int HYDRATION = 26;
    static final int FOOD = 35;
    static final int DRINK = 44;
    static final int BACK = 45;
    static final int HISTORY = 47;
    static final int COLLECTION = 51;
    private static final int ROW = 9;
    private static final int PARTS = 4;
    private static final int IDEAS = 3;

    public NutritionMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("nutrition.title"), 6);
    }

    /** De 0 a 24. Solo queda vacía con 0 y llena con 100. */
    static int steps(double amount) {
        int all = PIECES * PARTS;
        return amount <= 0 ? 0 : amount >= 100 ? all : Math.clamp((int) (amount * all / 100), 1, all - 1);
    }

    /** Cuartos llenos de esa pieza. */
    static int piece(int steps, int index) {
        return Math.clamp(steps - index * PARTS, 0, PARTS);
    }

    static String model(Nutrient n, int quarters) {
        return "bar_" + n.id() + "_" + quarters;
    }

    private static Material icon(Nutrient n) {
        return switch (n) {
            case PROTEIN -> Material.COOKED_BEEF;
            case CARBS -> Material.BREAD;
            case FAT -> Material.HONEYCOMB;
            case FRUIT -> Material.APPLE;
            case VEGETABLE -> Material.CARROT;
            case HYDRATION -> Material.WATER_BUCKET;
        };
    }

    private static Material pane(Nutrient n) {
        return switch (n) {
            case PROTEIN -> Material.RED_STAINED_GLASS_PANE;
            case CARBS -> Material.ORANGE_STAINED_GLASS_PANE;
            case FAT -> Material.YELLOW_STAINED_GLASS_PANE;
            case FRUIT -> Material.PINK_STAINED_GLASS_PANE;
            case VEGETABLE -> Material.LIME_STAINED_GLASS_PANE;
            case HYDRATION -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
        };
    }

    @Override
    public void build() {
        clear();
        button(BACK, Material.BARRIER, "general.back");
        button(HISTORY, Material.WRITABLE_BOOK, "nutrition.history", text("nutrition.history_about"));
        button(COLLECTION, Material.BUNDLE, "nutrition.collection", text("nutrition.collection_about"));
        NutritionService.View view = s.nutrition().get().view(player);
        if (view == null || view.profile().locked) {
            setItem(STATUS, MenuIcons.icon(Material.BARRIER, text("nutrition.locked"), List.of(text("nutrition.locked_about"))));
            return;
        }
        for (Nutrient n : Nutrient.FOOD) {
            double amount = view.profile().bars.get(n);
            Component name = amount(n, amount);
            int first = n.ordinal() * ROW;
            setItem(first, MenuIcons.icon(icon(n), name, List.of()));
            for (int i = 0; i < PIECES; i++) {
                int quarters = piece(steps(amount), i);
                setItem(first + 1 + i, CookingMenus.model(MenuIcons.icon(quarters == 0 ? Material.GRAY_STAINED_GLASS_PANE : pane(n),
                        name, List.of()), model(n, quarters)));
            }
        }
        setItem(STATUS, MenuIcons.icon(switch (view.level()) {
            case LOW -> Material.ROTTEN_FLESH;
            case NORMAL -> Material.BOWL;
            case BALANCED -> Material.GOLDEN_CARROT;
            case EXCELLENT -> Material.GOLDEN_APPLE;
        }, text("nutrition.level", "level", view.level()), status(view)));
        setItem(STREAK, streak(view.profile()));
        setItem(HYDRATION, MenuIcons.icon(icon(Nutrient.HYDRATION), amount(Nutrient.HYDRATION, view.hydration()),
                List.of(text(view.ownHydration() ? "nutrition.hydration" : "nutrition.thirst"))));
        effect(FOOD, view.food(), view.profile().food, Material.RABBIT_STEW, "nutrition.no_food");
        effect(DRINK, view.drink(), view.profile().drink, Material.HONEY_BOTTLE, "nutrition.no_drink");
    }

    private Component amount(Nutrient n, double amount) {
        return text("nutrition.amount", "nutrient", n, "amount", (int) Math.floor(amount));
    }

    private void effect(int slot, FoodEffect effect, Profile.Active active, Material icon, String none) {
        setItem(slot, effect == null || active == null ? MenuIcons.icon(Material.GLASS_BOTTLE, text(none), List.of(text("nutrition.no_effect_about")))
                : MenuIcons.icon(icon, s.nutrition().get().effectLine(effect, active.ticksLeft()), List.of()));
    }

    private static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }

    /** Lo que da su nivel y lo que falta para el siguiente. */
    private List<Component> status(NutritionService.View view) {
        NutritionRules rules = s.content().nutrition();
        Level level = view.level();
        List<Component> lore = new ArrayList<>();
        if (level.compareTo(Level.BALANCED) >= 0) {
            lore.add(text("nutrition.bonus_life", "percent", percent(rules.regeneration() - 1)));
            lore.add(text("nutrition.bonus_hunger", "percent", percent(1 - rules.hunger())));
        }
        if (level == Level.EXCELLENT) {
            lore.add(text("nutrition.bonus_speed", "percent", percent(rules.speed())));
            return lore;
        }
        if (level == Level.LOW && rules.penalties()) {
            lore.add(text("nutrition.penalty", "percent", percent(rules.speed())));
        }
        double goal = level == Level.LOW ? rules.low() : level == Level.NORMAL ? rules.balanced() : rules.excellent();
        Nutrients bars = view.profile().bars;
        List<Nutrient> missing = new ArrayList<>(Nutrient.FOOD.stream().filter(n -> bars.get(n) < goal).toList());
        if (view.ownHydration() && bars.get(Nutrient.HYDRATION) < goal) {
            missing.add(Nutrient.HYDRATION);
        }
        if (missing.isEmpty()) {
            return lore; // acaba de cambiar: el nivel se pone al día cada segundo
        }
        lore.add(text("nutrition.missing", "level", Level.values()[level.ordinal() + 1], "list",
                list(missing.stream().map(n -> text("enum.Nutrient." + n.name())).toList())));
        List<Component> ideas = view.profile().tried.stream().map(s.content()::item).flatMap(Optional::stream).map(CookItem::ref)
                .filter(dish -> help(dish, missing) > 0).sorted(Comparator.comparingDouble((ItemRef dish) -> -help(dish, missing)))
                .limit(IDEAS).map(s::name).toList();
        if (!ideas.isEmpty()) {
            lore.add(text("nutrition.given_by", "list", list(ideas)));
        }
        return lore;
    }

    private double help(ItemRef dish, List<Nutrient> missing) {
        Nutrients gives = s.kitchen().nutrients().of(dish);
        return missing.stream().mapToDouble(gives::get).sum();
    }

    /** Cada segundo: las barras bajan solas. */
    public void tick() {
        build();
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new HubMenu(player, s).open();
        } else if (slot == HISTORY) {
            new HistoryMenu(player, s).open();
        } else if (slot == COLLECTION) {
            new CollectionMenu(player, s).open();
        }
    }
}
