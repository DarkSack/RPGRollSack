package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.Chain;
import com.sack.rpgroll.cooking.station.ChainService;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** «Preparar todo»: antes de empezar, los pasos y lo que falta; después, cómo va cada uno. */
public final class ChainMenu extends CookingMenu {

    static final String ID = "chain";
    /** Lo que falta y los pasos, desde la casilla 0. */
    static final int ROWS = 36;
    static final int LESS = 38;
    static final int DISH = 40;
    static final int MORE = 42;
    static final int BACK = 45;
    static final int GO = 49;

    /** Desde donde se encarga, o la despensa que guarda el pedido. */
    private final Station at;
    private final Recipe recipe;
    /** El pedido, o null si aún no se ha hecho. */
    private final Chain<ItemStack> chain;
    private final Runnable back;
    private int batches = 1;
    private List<Recipe> shown = List.of();

    ChainMenu(Player player, CookingServices s, Station at, Recipe recipe, Runnable back) {
        super(player, s, ID, s.lang().component("chain.title"), 6);
        this.at = at;
        this.recipe = recipe;
        this.chain = null;
        this.back = back;
    }

    ChainMenu(Player player, CookingServices s, Station pantry, Chain<ItemStack> chain, Runnable back) {
        super(player, s, ID, s.lang().component("chain.title"), 6);
        this.at = pantry;
        this.recipe = s.content().recipe(chain.recipe()).orElse(null);
        this.chain = chain;
        this.back = back;
        this.batches = chain.batches();
    }

    @Override
    public void build() {
        clear();
        button(BACK, Material.BARRIER, "general.back");
        if (chain == null) {
            plan();
        } else {
            progress();
        }
    }

    private void plan() {
        ChainService.Plan plan = s.chains().plan(player, at, recipe, batches);
        List<ItemStack> icons = new ArrayList<>();
        List<Recipe> of = new ArrayList<>();
        for (CookPlan.Missing missing : plan.plan().missing()) {
            ItemRef first = missing.part().options().getFirst();
            Component name = missing.part().options().size() > 1 ? text("recipe.or_similar", "item", s.name(first)) : s.name(first);
            icons.add(MenuIcons.withLore(s.item(first, missing.amount()), List.of(text("steps.missing", "amount", missing.amount(), "item", name))));
            of.add(null);
        }
        for (CookPlan.Step step : plan.plan().steps()) {
            Recipe r = step.recipe();
            List<Component> lore = new ArrayList<>();
            lore.add(text(plan.absent().contains(r.station()) ? "chain.absent" : "recipe.station", "station", s.name(r.station())));
            if (r.utensil() != null && plan.utensils().contains(r.utensil())) {
                lore.add(text("chain.no_utensil", "item", s.name(s.utensil(r.utensil()))));
            }
            lore.addAll(locked(r));
            lore.add(text("steps.batches", "batches", step.batches()));
            lore.add(text("station.see_recipe"));
            icons.add(MenuIcons.withLore(dish(r), lore));
            of.add(r);
        }
        show(icons, of);
        boolean ready = plan.plan().missing().isEmpty() && plan.absent().isEmpty() && plan.unknown().isEmpty();
        int steps = plan.plan().steps().stream().mapToInt(CookPlan.Step::batches).sum();
        setItem(DISH, MenuIcons.withLore(s.item(recipe.output(), recipe.amount() * batches), List.of(text("steps.batches", "batches", batches),
                text("chain.total", "count", steps))));
        setItem(LESS, batches > 1 ? CookingMenus.model(MenuIcons.icon(Material.ARROW, text("chain.less"), List.of()), CookingMenus.PREVIOUS) : null);
        setItem(MORE, batches < StationService.MAX_BATCHES ? CookingMenus.model(MenuIcons.icon(Material.ARROW, text("chain.more"), List.of()),
                CookingMenus.FOLLOWING) : null);
        setItem(GO, ready ? MenuIcons.icon(Material.LIME_DYE, text("chain.start"), List.of(text("chain.start_about"), text("chain.start_supply")))
                : MenuIcons.icon(Material.GRAY_DYE, text("chain.not_ready"), List.of(text("chain.not_ready_about"))));
    }

    private void progress() {
        List<ItemStack> icons = new ArrayList<>();
        List<Recipe> of = new ArrayList<>();
        for (ChainService.Progress step : s.chains().progress(at, chain)) {
            Recipe r = s.content().recipe(step.recipe()).orElse(null);
            if (r == null) {
                continue;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(text("recipe.station", "station", s.name(r.station())));
            lore.add(text("chain.progress", "done", step.done(), "total", step.total()));
            if (step.lacks() != null) {
                lore.add(waiting(step.lacks()));
            }
            ItemStack icon = MenuIcons.withLore(dish(r), lore);
            icons.add(step.cooking() > 0 ? MenuIcons.glow(icon) : icon);
            of.add(r);
        }
        show(icons, of);
        if (recipe != null) {
            setItem(DISH, MenuIcons.withLore(s.item(recipe.output(), recipe.amount() * batches), List.of(text("steps.batches", "batches", batches))));
        }
        setItem(GO, chain.closing() ? MenuIcons.icon(Material.CHEST, text("chain.collect"), List.of(text("chain.no_space")))
                : MenuIcons.icon(Material.RED_DYE, text("chain.cancel"), List.of(text("chain.cancel_about"))));
    }

    private void show(List<ItemStack> icons, List<Recipe> of) {
        shown = of;
        for (int i = 0; i < Math.min(ROWS, icons.size()); i++) {
            setItem(i, icons.get(i));
        }
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            back.run();
        } else if (slot >= 0 && slot < Math.min(ROWS, shown.size())) {
            if (shown.get(slot) != null) {
                new RecipeMenu(player, s, shown.get(slot).output(), this::reopen).open();
            }
        } else if (slot == GO) {
            if (chain == null) {
                start();
            } else if (s.chains().cancel(player, at, chain.id())) {
                back.run();
            } else {
                s.lang().send(player, "chain.not_yours");
            }
        } else if (chain == null && (slot == LESS && batches > 1 || slot == MORE && batches < StationService.MAX_BATCHES)) {
            batches += slot == LESS ? -1 : 1;
            build();
        }
    }

    private void reopen() {
        ChainMenu again = chain == null ? new ChainMenu(player, s, at, recipe, back) : new ChainMenu(player, s, at, chain, back);
        again.batches = batches;
        again.open();
    }

    private void start() {
        ChainService.Result result = s.chains().start(player, at, recipe, batches);
        s.lang().send(player, switch (result) {
            case OK -> "chain.started";
            case NO_PANTRY -> "chain.no_pantry";
            case NOT_ENOUGH -> "chain.not_enough";
            case NO_STATION -> "chain.no_station";
            case NOT_KNOWN -> "chain.not_known";
            case FULL -> "chain.full";
            case TOO_LONG -> "chain.too_long";
        });
        if (result == ChainService.Result.OK) {
            new KitchenMenu(player, s, at).open();
        }
    }

    /** Cada segundo, con el pedido en marcha. */
    public void tick() {
        if (chain == null) {
            return;
        }
        if (at.state().chains().contains(chain)) {
            build();
        } else {
            back.run(); // ya acabó
        }
    }
}
