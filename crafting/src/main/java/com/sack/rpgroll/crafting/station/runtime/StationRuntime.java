package com.sack.rpgroll.crafting.station.runtime;

import com.sack.rpgroll.util.ComponentUtils;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;

/**
 * Estado en vivo de UNA estación personalizada colocada en el mundo: su
 * inventario propio, qué receta está procesando (si alguna), cuánto avanzó y
 * cuánto combustible le queda. {@link StationProcessingEngine} es quien
 * muta este estado tick a tick; esta clase es solo el contenedor.
 */
public class StationRuntime {

    private final String key;
    private final String stationDefId;
    private final String world;
    private final int x;
    private final int y;
    private final int z;
    private Inventory inventory;
    private Component title;

    private String activeRecipeId;
    private int progressTicks;
    private int fuelTicksRemaining;
    private UUID lastPlayerId;
    private int tier = 1;
    private final List<ItemStack> consumedForCurrentRecipe = new ArrayList<>();

    public StationRuntime(String stationDefId, String world, int x, int y, int z, int inventorySize, String guiTitle) {
        this.stationDefId = stationDefId;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.key = keyOf(world, x, y, z);
        this.title = ComponentUtils.parse(guiTitle);
        this.inventory = Bukkit.createInventory(null, inventorySize, title);
    }

    public static String keyOf(String world, int x, int y, int z) {
        return world + ";" + x + ";" + y + ";" + z;
    }

    public String key() {
        return key;
    }

    public String stationDefId() {
        return stationDefId;
    }

    public String world() {
        return world;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public Inventory inventory() {
        return inventory;
    }

    /** Si su ventana ya es de ese tamaño y con ese título: ninguno de los dos se cambia sin hacer otra. */
    boolean looks(int size, Component wanted) {
        return inventory.getSize() == size && title.equals(wanted);
    }

    /** Pasa lo que guarda a una ventana nueva; la de antes queda vacía. */
    void rebuild(int size, Component newTitle) {
        Inventory old = inventory;
        title = newTitle;
        inventory = Bukkit.createInventory(null, size, title);
        for (int slot = 0; slot < Math.min(size, old.getSize()); slot++) {
            inventory.setItem(slot, old.getItem(slot));
        }
        old.clear();
    }

    public String activeRecipeId() {
        return activeRecipeId;
    }

    public void startRecipe(String recipeId) {
        this.activeRecipeId = recipeId;
        this.progressTicks = 0;
    }

    public void clearRecipe() {
        this.activeRecipeId = null;
        this.progressTicks = 0;
        this.consumedForCurrentRecipe.clear();
    }

    /** Copia de exactamente qué se sacó del inventario para iniciar la receta en curso — para poder devolverlo si falla. */
    public List<ItemStack> consumedForCurrentRecipe() {
        return List.copyOf(consumedForCurrentRecipe);
    }

    public void setConsumedForCurrentRecipe(List<ItemStack> items) {
        consumedForCurrentRecipe.clear();
        consumedForCurrentRecipe.addAll(items);
    }

    public boolean isProcessing() {
        return activeRecipeId != null;
    }

    public int progressTicks() {
        return progressTicks;
    }

    public void advance(int ticks) {
        progressTicks += ticks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public int fuelTicksRemaining() {
        return fuelTicksRemaining;
    }

    public void addFuelTicks(int ticks) {
        fuelTicksRemaining += ticks;
    }

    public void consumeFuelTicks(int ticks) {
        fuelTicksRemaining = Math.max(0, fuelTicksRemaining - ticks);
    }

    public UUID lastPlayerId() {
        return lastPlayerId;
    }

    public void setLastPlayerId(UUID lastPlayerId) {
        this.lastPlayerId = lastPlayerId;
    }

    public int tier() {
        return tier;
    }

    public void setTier(int tier) {
        this.tier = Math.max(1, tier);
    }

}
