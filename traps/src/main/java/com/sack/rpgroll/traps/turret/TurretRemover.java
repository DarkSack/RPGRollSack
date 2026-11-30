package com.sack.rpgroll.traps.turret;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.ammo.AmmoItem;
import com.sack.rpgroll.traps.ammo.AmmoManager;
import com.sack.rpgroll.traps.gui.turret.TurretAmmoGUI;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

/** Da de baja una torreta colocada, igual al romperla que con /trapadmin turret remove. */
public record TurretRemover(Plugin plugin, PlacedTurretManager placedTurrets, TurretManager turrets,
        TurretEngine engine, AmmoManager ammoManager, LangManager lang) {

    /** Cierra su cofre, suelta la munición cargada y la quita del registro y del mundo. No toca el bloque. */
    public boolean unregister(String placementId) {

        // Primero se cierra su cofre si alguien lo mira: el cierre guarda el stock.
        TurretAmmoGUI.closeFor(placementId);

        PlacedTurret placed = placedTurrets.get(placementId).orElse(null);

        if (placed == null) {
            return false;
        }

        Location at = placed.location();

        if (at != null) {
            placed.ammo().forEach((ammoId, amount) -> ammoManager.get(ammoId).ifPresent(ammo -> {
                int remaining = amount;
                while (remaining > 0) {
                    int batch = Math.min(remaining, ammo.icon().getMaxStackSize());
                    at.getWorld().dropItemNaturally(at, AmmoItem.create(plugin, ammo, lang, batch));
                    remaining -= batch;
                }
            }));
        }

        engine.despawnVisual(placementId);
        return placedTurrets.remove(placementId);
    }

    /** Como {@link #unregister}, y además quita su bloque si sigue siendo el de esa torreta. */
    public boolean removeWithBlock(String placementId) {

        PlacedTurret placed = placedTurrets.get(placementId).orElse(null);

        if (!unregister(placementId)) {
            return false;
        }

        Location at = placed.location();
        Material base = turrets.get(placed.turretId()).map(definition -> baseOf(placed, definition)).orElse(null);

        if (at != null && base != null) {
            Block block = at.getBlock();
            if (block.getType() == base) {
                block.setType(Material.AIR);
            }
        }

        return true;
    }

    /** Sin base-block solo hay bloque si la puso un jugador: el del ítem ({@link TurretItem}). */
    private static Material baseOf(PlacedTurret placed, TurretDefinition definition) {
        return definition.baseBlock() != null || placed.owner() == null
                ? definition.baseBlock() : Material.DISPENSER;
    }

}
