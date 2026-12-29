package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.crop.Climate;
import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.crop.CropLogic;
import com.sack.rpgroll.cooking.crop.CropLook;
import com.sack.rpgroll.cooking.crop.CropService;
import com.sack.rpgroll.cooking.crop.Plant;
import com.sack.rpgroll.cooking.crop.Season;
import com.sack.rpgroll.cooking.crop.Soil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Cómo va una planta y qué la frena. */
public final class PlantMenu extends CookingMenu {

    static final String ID = "plant";
    static final int PLANT = 4;
    static final int CLIMATE = 10;
    static final int WATER = 12;
    static final int SOIL = 14;
    static final int FOOD = 16;
    static final int ABOUT = 22;

    private final Block block;

    public PlantMenu(Player player, CookingServices s, Block block) {
        super(player, s, ID, s.lang().component("plant.title"), 3);
        this.block = block;
    }

    private CropService.Spot spot() {
        return s.crops().at(block).filter(spot -> spot.crop() != null).orElse(null);
    }

    @Override
    public void build() {
        clear();
        CropService.Spot spot = spot();
        if (spot == null) {
            return;
        }
        Crop crop = spot.crop();
        Plant plant = spot.plant();
        setItem(PLANT, MenuIcons.named(s.cropIcon().apply(CropLook.look(crop, plant)), s.name(crop.item()), state(spot)));

        Climate here = s.crops().ground().climate(spot.block());
        setItem(CLIMATE, MenuIcons.icon(Material.SUNFLOWER, text("plant.climate", "heat", here.heat(), "damp", here.damp()),
                climate(spot, here)));

        if (!crop.bed().dries()) {
            setItem(WATER, MenuIcons.icon(Material.WATER_BUCKET, text("plant.no_water"), List.of(text("plant.no_water_about"))));
        } else {
            boolean wet = s.crops().ground().wet(spot.block().getRelative(BlockFace.DOWN));
            Component water = factor(CropLogic.water(crop, wet));
            setItem(WATER, MenuIcons.icon(wet ? Material.WATER_BUCKET : Material.BUCKET, text(wet ? "plant.wet" : "plant.dry"),
                    wet ? List.of(water) : List.of(water, text("plant.dry_about"))));
        }

        Soil soil = spot.soil();
        setItem(SOIL, MenuIcons.icon(Material.COARSE_DIRT, text("plant.soil", "level", soil.level()), plant.fruit
                ? List.of(text("plant.fruit_soil"))
                : List.of(factor(CropLogic.soil(soil)), text("plant.fertility", "amount", soil.fertility()), text("plant.soil_about"))));

        setItem(FOOD, MenuIcons.icon(Material.BONE_MEAL, text("plant.food"), List.of(
                text(plant.boosted ? "plant.boosted" : "plant.not_boosted"), text(plant.rich ? "plant.rich" : "plant.not_rich"),
                text(plant.fine ? "plant.fine" : "plant.not_fine"), text("plant.food_about"))));
        button(ABOUT, Material.BOOK, "plant.about");
    }

    private List<Component> state(CropService.Spot spot) {
        Plant plant = spot.plant();
        List<Component> lore = new ArrayList<>();
        if (s.crops().climbs(spot)) {
            lore.add(text("plant.climbing", "factor", String.valueOf(CropLogic.CLIMBING)));
        }
        if (spot.ready()) {
            lore.add(text("crop.ripe"));
            return lore;
        }
        lore.add(text("crop.stage", "number", plant.stage + 1, "total", Crop.STAGES));
        double speed = s.crops().speed(spot);
        if (s.crops().cramped(spot)) {
            lore.add(text("plant.waiting"));
        } else if (speed == 0) {
            lore.add(text(switch (spot.crop().light()) {
                case DARK -> "plant.bright";
                case NIGHT -> "plant.day";
                case SUN, ANY -> "plant.dark";
            }));
        } else {
            boolean sapling = spot.crop().form() == Crop.Form.TREE && !plant.fruit;
            double left = (Crop.RIPE - plant.stage) * (double) CropLogic.ticks(spot.crop(), plant) - plant.progress;
            lore.add(text(sapling ? "plant.grows_up" : "plant.left", "minutes", CropMenu.minutes(left / speed)));
        }
        return lore;
    }

    private List<Component> climate(CropService.Spot spot, Climate here) {
        if (s.crops().sheltered(spot)) {
            return List.of(text("plant.sheltered"));
        }
        List<Component> lore = new ArrayList<>(List.of(factor(CropLogic.climate(spot.crop().likes(here)))));
        Season season = s.crops().season(spot);
        if (season != null) {
            lore.add(text("plant.season", "season", season));
            lore.add(factor(CropLogic.season(spot.crop(), season)));
        }
        return lore;
    }

    private Component factor(double factor) {
        return text(factor < 1 ? "plant.bad" : "plant.good", "factor", String.valueOf(factor));
    }

    /** Cada segundo: lo que se ve cambia solo. */
    public void tick() {
        if (spot() == null) {
            player.closeInventory();
        } else {
            build();
        }
    }

    @Override
    void clicked(int slot) {
        CropService.Spot spot = spot();
        if (slot == ABOUT && spot != null) {
            new CropMenu(player, s, spot.crop(), () -> new PlantMenu(player, s, block).open()).open();
        }
    }
}
