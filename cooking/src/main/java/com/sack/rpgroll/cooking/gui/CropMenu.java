package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.crop.CropLook;
import com.sack.rpgroll.cooking.crop.Plant;
import com.sack.rpgroll.cooking.model.Recipe;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** La ficha de un cultivo: sus etapas, dónde va, de dónde sale la semilla y qué se cocina con él. */
public final class CropMenu extends CookingMenu {

    static final String ID = "crop";
    static final int ITEM = 4;
    static final int STAGES = 19;
    static final int CLIMATE = 28;
    static final int SOURCE = 30;
    static final int YIELD = 32;
    static final int SOIL = 34;
    static final int USES = 37;
    static final int MAX_USES = 7;
    static final int BACK = 45;

    private final Crop crop;
    private final Runnable back;
    private List<Recipe> uses = List.of();

    public CropMenu(Player player, CookingServices s, Crop crop, Runnable back) {
        super(player, s, ID, s.lang().component("crop.title"), 6);
        this.crop = crop;
        this.back = back;
    }

    @Override
    public void build() {
        clear();
        boolean tree = crop.form() == Crop.Form.TREE;
        setItem(ITEM, MenuIcons.withLore(s.item(crop.item(), 1), List.of(text("crop.seed", "item", s.name(crop.seed())))));
        if (tree) {
            tree();
        } else {
            for (int stage = 0; stage < Crop.STAGES; stage++) {
                stage(STAGES + stage, stage + 1, Crop.STAGES, look(stage, false), stage < Crop.RIPE ? crop.stageTicks() : 0);
            }
        }
        setItem(CLIMATE, MenuIcons.icon(Material.SUNFLOWER, text("crop.climate"), List.of(
                text("crop.heat", "list", crop.heat().size() == 3 ? text("crop.any") : list(crop.heat(), this::constant)),
                text("crop.damp", "list", crop.damp().isEmpty() ? text("crop.any") : list(crop.damp(), this::constant)),
                text("crop.outside"))));
        setItem(SOURCE, MenuIcons.named(s.item(crop.seed(), 1), text("crop.source"), source()));
        List<Component> yield = new ArrayList<>(List.of(text("crop.yield_more"), tree ? text("crop.fruit", "minutes", minutes(crop.fruitTicks()))
                : text(crop.regrow() == Crop.REPLANT ? "crop.replants" : "crop.regrows")));
        if (s.crops().advanced().trellises() && s.content().climbers().contains(crop.id())) {
            yield.add(text("crop.climbs"));
        }
        setItem(YIELD, MenuIcons.icon(Material.CHEST, text("crop.yield", "min", crop.min(), "max", crop.max()), yield));
        List<Component> soil = new ArrayList<>(List.of(text(switch (crop.bed()) {
            case FARMLAND -> "crop.on_farmland";
            case DIRT -> "crop.on_dirt";
            case WATER -> "crop.on_water";
            case LOG -> "crop.on_log";
            case SOUL -> "crop.on_soul";
        })));
        if (s.crops().advanced().planters() && !tree && (crop.bed() == Crop.Bed.FARMLAND || crop.bed() == Crop.Bed.DIRT)) {
            soil.add(text("crop.on_planter"));
        }
        if (crop.light() == Crop.Light.DARK || crop.light() == Crop.Light.NIGHT) {
            soil.add(text(crop.light() == Crop.Light.DARK ? "crop.in_the_dark" : "crop.at_night"));
        }
        if (crop.form() == Crop.Form.TALL) {
            soil.add(text("crop.tall"));
        }
        setItem(SOIL, MenuIcons.icon(switch (crop.bed()) {
            case FARMLAND -> Material.FARMLAND;
            case DIRT -> Material.GRASS_BLOCK;
            case WATER -> Material.WATER_BUCKET;
            case LOG -> Material.OAK_LOG;
            case SOUL -> Material.SOUL_SAND;
        }, text("crop.soil"), soil));
        uses = s.content().using(crop.item()).stream().limit(MAX_USES).toList();
        for (int i = 0; i < uses.size(); i++) {
            setItem(USES + i, MenuIcons.withLore(dish(uses.get(i)), List.of(text("station.see_recipe"))));
        }
        button(BACK, Material.BARRIER, "general.back");
    }

    private void tree() {
        stage(STAGES, 1, 2, look(0, false), crop.stageTicks() * 2);
        stage(STAGES + 1, 2, 2, look(Crop.RIPE - 1, false), crop.stageTicks() * 2);
        setItem(STAGES + 2, MenuIcons.icon(crop.tree().leaves(), text("crop.grown"),
                List.of(text("crop.grown_about", "minutes", minutes(crop.stageTicks() * Crop.RIPE)))));
        stage(STAGES + 3, 1, 2, look(Crop.RIPE - 1, true), crop.fruitTicks());
        stage(STAGES + 4, 2, 2, look(Crop.RIPE, true), 0);
    }

    private String look(int stage, boolean fruit) {
        Plant plant = new Plant(crop.id(), 0);
        plant.stage = stage;
        plant.fruit = fruit;
        return CropLook.look(crop, plant);
    }

    /** @param ticks lo que dura, o 0 si es la madura */
    private void stage(int slot, int number, int total, String look, int ticks) {
        ItemStack icon = s.cropIcon().apply(look);
        setItem(slot, MenuIcons.named(icon, text("crop.stage", "number", number, "total", total),
                List.of(ticks == 0 ? text("crop.ripe") : text("crop.stage_time", "minutes", minutes(ticks)))));
    }

    private List<Component> source() {
        Crop.SeedSource from = crop.source();
        List<Component> lore = new ArrayList<>();
        if (!from.blocks().isEmpty() && from.chance() > 0) {
            lore.add(text("crop.source_break", "list", list(from.blocks(), m -> Component.translatable("block.minecraft." + lower(m)))));
            if (!from.heat().isEmpty()) {
                lore.add(text("crop.heat", "list", list(from.heat(), this::constant)));
            }
            if (!from.damp().isEmpty()) {
                lore.add(text("crop.damp", "list", list(from.damp(), this::constant)));
            }
            if (!from.biomes().isEmpty()) {
                lore.add(text("crop.source_biomes", "list", list(from.biomes().stream().sorted().toList(),
                        b -> Component.translatable("biome.minecraft." + b))));
            }
        }
        if (!from.chests().isEmpty() && from.chestChance() > 0) {
            lore.add(text("crop.source_chests", "list", list(from.chests().stream().sorted().map(c -> text("chest." + c)).distinct().toList(),
                    c -> c)));
        }
        lore.add(text("crop.source_more"));
        s.crops().crosses(crop).forEach(c -> lore.add(text("crop.crossed", "a", grown(c.a()), "b", grown(c.b()), "percent", Math.round(c.chance() * 100))));
        return lore;
    }

    private Component grown(String id) {
        return s.content().crop(id).map(c -> s.name(c.item())).orElseGet(() -> Component.text(id));
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private Component constant(Enum<?> value) {
        return text("general.value", "value", value);
    }

    private static <T> Component list(Collection<T> values, Function<T, Component> name) {
        return Component.join(JoinConfiguration.commas(true), values.stream().map(name).toList());
    }

    /** Con medio minuto si hace falta: 2,5. */
    static String minutes(double ticks) {
        double minutes = Math.max(0.5, Math.round(ticks / 600) / 2.0);
        return minutes == Math.rint(minutes) ? String.valueOf((long) minutes) : String.valueOf(minutes);
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            back.run();
        } else if (slot >= USES && slot < USES + uses.size()) {
            new RecipeMenu(player, s, uses.get(slot - USES).output(), () -> new CropMenu(player, s, crop, back).open()).open();
        }
    }
}
