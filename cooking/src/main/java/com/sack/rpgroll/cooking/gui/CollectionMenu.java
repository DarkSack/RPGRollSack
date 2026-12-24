package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.nutrition.NutritionService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Todos los platos: los probados, a color; los que faltan, tapados. */
public final class CollectionMenu extends PagedMenu<CookItem> {

    static final String ID = "collection";
    static final String UNTRIED = "untried";
    static final int HEARTS = 47;

    public CollectionMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("nutrition.collection_title"));
    }

    private NutritionService.View view() {
        NutritionService.View view = s.nutrition().get().view(player);
        return view == null || view.profile().locked ? null : view;
    }

    @Override
    List<CookItem> entries() {
        return view() == null ? List.of() : s.content().items().stream().filter(i -> i.kind().edible()).toList();
    }

    @Override
    ItemStack icon(CookItem dish) {
        return view().profile().tried.contains(dish.id()) ? MenuIcons.withLore(s.item(dish.ref(), 1), gives(dish.ref()))
                : CookingMenus.model(MenuIcons.icon(Material.GRAY_DYE, s.name(dish.ref()), List.of(text("nutrition.untried"),
                        text("station.see_recipe"))), UNTRIED);
    }

    @Override
    String empty() {
        return "book.empty";
    }

    @Override
    void chosen(CookItem dish) {
        new RecipeMenu(player, s, dish.ref(), () -> new CollectionMenu(player, s).open()).open();
    }

    @Override
    void back() {
        new NutritionMenu(player, s).open();
    }

    @Override
    void extras() {
        NutritionService.View view = view();
        if (view == null) {
            setItem(HEARTS, MenuIcons.icon(Material.BARRIER, text("nutrition.locked"), List.of(text("nutrition.locked_about"))));
            return;
        }
        long tried = entries().stream().filter(i -> view.profile().tried.contains(i.id())).count();
        Component next = s.content().nutrition().hearts().stream().filter(n -> n > tried && n <= entries().size()).findFirst()
                .map(n -> text("nutrition.next_heart", "count", n)).orElseGet(() -> text("nutrition.all_hearts"));
        setItem(HEARTS, MenuIcons.icon(Material.GLISTERING_MELON_SLICE, text("nutrition.tried", "count", tried, "total", entries().size()),
                List.of(text("nutrition.hearts", "count", view.hearts()), next)));
    }
}
