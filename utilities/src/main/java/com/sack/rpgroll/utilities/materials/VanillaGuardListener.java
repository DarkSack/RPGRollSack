package com.sack.rpgroll.utilities.materials;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import org.bukkit.Keyed;
import org.bukkit.block.Crafter;
import org.bukkit.block.Furnace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.LoomInventory;
import org.bukkit.inventory.StonecutterInventory;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.persistence.PersistentDataType;

import java.util.function.Predicate;

/**
 * Un ítem de Utilities (material, comprimido o dispositivo) no se gasta como su material vanilla: ni en recetas que no
 * son nuestras, ni en las estaciones, ni como combustible, ni pagando a un aldeano. Un comprimido tampoco se coloca.
 * Misma idea que el RecipeGuardListener de RPGRoll-Items, pero aquí basta con mirar si lleva nuestro id.
 */
public final class VanillaGuardListener implements Listener {
    private final MaterialItems materials;
    private final Predicate<Recipe> acceptsOurs;

    /** {@code acceptsOurs}: las recetas que sí pueden gastar ítems nuestros (hoy solo la compresión). */
    public VanillaGuardListener(MaterialItems materials, Predicate<Recipe> acceptsOurs) {
        this.materials = materials;
        this.acceptsOurs = acceptsOurs;
    }

    static boolean ours(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(com.sack.rpgroll.utilities.registry.UtilitiesItems.ID_KEY, PersistentDataType.STRING);
    }

    private static boolean anyOurs(ItemStack[] items) {
        if (items != null) {
            for (ItemStack i : items) {
                if (ours(i)) return true;
            }
        }
        return false;
    }

    private boolean foreign(Recipe recipe) {
        return !acceptsOurs.test(recipe);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent e) {
        if (e.getRecipe() != null && foreign(e.getRecipe()) && anyOurs(e.getInventory().getMatrix())) {
            e.getInventory().setResult(null);
        }
    }

    /** HIGHEST: después de que la compresión fije su resultado (HIGH). Sin nodo explícito en falso, se permite. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraftPermission(PrepareItemCraftEvent e) {
        if (e.getRecipe() instanceof Keyed k && k.getKey().getNamespace().equals(UtilRecipe.KEY_NAMESPACE)
                && !UtilRecipe.allowed(e.getView().getPlayer(), k.getKey().getKey())) {
            e.getInventory().setResult(null);
        }
    }

    /** Yunque, afiladora, herrería, cartografía, telar y cortapiedras: ninguno tiene recetas nuestras. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareResult(PrepareResultEvent e) {
        if (anyOurs(e.getInventory().getContents())) {
            e.setResult(null);
        }
    }

    /** Por si la estación no pasa por PrepareResultEvent: coger el resultado con un ítem nuestro de entrada no vale. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onResultClick(InventoryClickEvent e) {
        Inventory inv = e.getClickedInventory();
        if (e.getSlotType() == InventoryType.SlotType.RESULT
                && (inv instanceof StonecutterInventory || inv instanceof LoomInventory || inv instanceof CartographyInventory)
                && anyOurs(inv.getContents())) {
            e.setCancelled(true);
        }
    }

    /** Ni como combustible ni encendiendo el horno para fundir uno nuestro (si no, se quemaría el combustible en vano). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent e) {
        if (ours(e.getFuel()) || e.getBlock().getState(false) instanceof Furnace f && ours(f.getInventory().getSmelting())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCook(BlockCookEvent e) {
        if (foreign(e.getRecipe()) && ours(e.getSource())) {
            e.setCancelled(true);
        }
    }

    /** Un aldeano acepta ítems con componentes de más: se mira lo que de verdad paga el jugador. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTrade(PlayerPurchaseEvent e) {
        if (e.getPlayer().getOpenInventory().getTopInventory() instanceof MerchantInventory m
                && (ours(m.getItem(0)) || ours(m.getItem(1)))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrew(BrewEvent e) {
        if (ours(e.getContents().getIngredient())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent e) {
        if (foreign(e.getRecipe()) && e.getBlock().getState(false) instanceof Crafter c
                && anyOurs(c.getInventory().getContents())) {
            e.setCancelled(true);
        }
    }

    /** LOW: antes de que nadie trate el bloque como colocado. Los dispositivos no son materiales y siguen su camino. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (materials.idOf(e.getItemInHand()).isPresent()) {
            e.setCancelled(true);
        }
    }
}
