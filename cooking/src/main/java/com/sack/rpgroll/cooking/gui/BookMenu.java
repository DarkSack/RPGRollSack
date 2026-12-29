package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.StationService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Todo lo que se cocina. */
public final class BookMenu extends PagedMenu<Recipe> {

    static final String ID = "book";
    static final int SECTION = 47;
    static final int READY = 52;

    /** Lo que se enseña; {@code kind} null es todo. */
    public enum Section {
        ALL(null, Material.BOOKSHELF), FOOD(ItemKind.FOOD, Material.COOKED_BEEF), DRINK(ItemKind.DRINK, Material.POTION),
        FEAST(ItemKind.FEAST, Material.CAKE), PREP(ItemKind.PREP, Material.WHEAT);

        private final ItemKind kind;
        final Material icon;

        Section(ItemKind kind, Material icon) {
            this.kind = kind;
            this.icon = icon;
        }

        Section next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private Section section;
    private boolean ready;
    private Map<ItemRef, Integer> have = Map.of();

    /** @param ready solo lo que puede hacer ya con lo que lleva encima */
    public BookMenu(Player player, CookingServices s, Section section, boolean ready) {
        super(player, s, ID, s.lang().component("book.title"));
        this.section = section;
        this.ready = ready;
    }

    @Override
    List<Recipe> entries() {
        have = s.carried(player);
        return s.content().recipes().stream().filter(r -> section.kind == null
                        || s.content().item(r.output()).map(CookItem::kind).filter(section.kind::equals).isPresent())
                .filter(r -> !ready || craftable(r)).toList();
    }

    /** Aquí no hay estación donde mirar el agua: cuentan los cubos que lleva. */
    private boolean craftable(Recipe r) {
        return CookPlan.batches(r, have, 1) > 0 && r.water() <= measures("water_bucket") && r.milk() <= measures("milk_bucket")
                && s.cooks().knows(player, r);
    }

    private int measures(String bucket) {
        return have.getOrDefault(new ItemRef(ItemRef.VANILLA, bucket), 0) * StationService.BUCKET;
    }

    @Override
    ItemStack icon(Recipe r) {
        List<Component> lore = new ArrayList<>();
        lore.add(text("recipe.station", "station", s.name(r.station())));
        lore.addAll(locked(r));
        lore.addAll(needs(r, have));
        lore.add(text("station.see_recipe"));
        return MenuIcons.withLore(dish(r), lore);
    }

    @Override
    String empty() {
        return ready ? "book.nothing_ready" : "book.empty";
    }

    @Override
    void extras() {
        setItem(SECTION, MenuIcons.icon(section.icon, text("book.section", "section", section), List.of(text("general.change"))));
        button(READY, Material.CAMPFIRE, ready ? "book.show_all" : "hub.ready");
    }

    @Override
    void extraClicked(int slot) {
        if (slot == SECTION) {
            section = section.next();
            restart();
        } else if (slot == READY) {
            ready = !ready;
            restart();
        }
    }

    @Override
    void chosen(Recipe r) {
        new RecipeMenu(player, s, r.output(), () -> new BookMenu(player, s, section, ready).open()).open();
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }
}
