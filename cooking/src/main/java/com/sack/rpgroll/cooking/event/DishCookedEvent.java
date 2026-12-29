package com.sack.rpgroll.cooking.event;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Acabó una tanda de una receta: un plato o una preparación. Quien la encargó puede no estar conectado. Ya pasó: no se cancela. */
public final class DishCookedEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID cook;
    private final String recipe;
    private final ItemStack result;
    private final int quality;
    private final boolean edible;

    public DishCookedEvent(UUID cook, String recipe, ItemStack result, int quality, boolean edible) {
        this.cook = cook;
        this.recipe = recipe;
        this.result = result.clone();
        this.quality = quality;
        this.edible = edible;
    }

    public UUID getCook() {
        return cook;
    }

    /** Null si no está conectado. */
    public Player getPlayer() {
        return Bukkit.getPlayer(cook);
    }

    /** El id de la receta, como {@code tomato_soup}. */
    public String getRecipe() {
        return recipe;
    }

    /** Una copia de lo que salió en la tanda, con su cantidad. */
    public ItemStack getResult() {
        return result.clone();
    }

    /** De 0, común, a 4, legendaria. */
    public int getQuality() {
        return quality;
    }

    /** Si se come o se bebe; si no, es una preparación. */
    public boolean isEdible() {
        return edible;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
