package com.sack.rpgroll.cooking.integration;

import com.sack.rpgroll.common.crop.CropAdapter;
import com.sack.rpgroll.cooking.crop.CropService;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Optional;

/** Los cultivos de Cooking para las máquinas y los trabajadores de otros módulos. */
public record CookingCrops(CropService crops) implements CropAdapter {

    @Override
    public Optional<State> at(Block block) {
        return crops.at(block).filter(spot -> spot.crop() != null).map(spot -> new State(spot.crop().id(), spot.ready()));
    }

    @Override
    public List<ItemStack> harvest(Block block, Player owner) {
        return crops.collect(owner, block);
    }
}
