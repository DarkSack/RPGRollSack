package com.sack.rpgroll.cooking.event;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Un jugador recogió a mano un cultivo maduro de Cooking. Ya pasó: no se cancela. */
public final class CropHarvestedEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Block block;
    private final String crop;
    private final List<ItemStack> items;

    public CropHarvestedEvent(Player player, Block block, String crop, List<ItemStack> items) {
        super(player);
        this.block = block;
        this.crop = crop;
        this.items = items.stream().map(ItemStack::clone).toList();
    }

    public Block getBlock() {
        return block;
    }

    /** El id del cultivo, como {@code tomato}. */
    public String getCrop() {
        return crop;
    }

    /** Copias de lo que dio: la cosecha y, si las hubo, las semillas. */
    public List<ItemStack> getItems() {
        return items.stream().map(ItemStack::clone).toList();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
