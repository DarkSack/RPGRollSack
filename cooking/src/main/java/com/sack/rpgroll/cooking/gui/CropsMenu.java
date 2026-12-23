package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.crop.Crop;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Todo lo que se planta. */
public final class CropsMenu extends PagedMenu<Crop> {

    static final String ID = "crops";

    public CropsMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("crops.title"));
    }

    @Override
    List<Crop> entries() {
        return new ArrayList<>(s.content().crops());
    }

    @Override
    ItemStack icon(Crop crop) {
        return MenuIcons.withLore(s.item(crop.item(), 1), List.of(text("crop.seed", "item", s.name(crop.seed())), text("crop.see")));
    }

    @Override
    String empty() {
        return "crops.empty";
    }

    @Override
    void chosen(Crop crop) {
        new CropMenu(player, s, crop, () -> new CropsMenu(player, s).open()).open();
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }
}
