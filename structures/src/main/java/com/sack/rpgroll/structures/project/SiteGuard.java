package com.sack.rpgroll.structures.project;

import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;

/**
 * Nadie toca una obra a medias ({@link ProjectService#siteAt}) salvo con {@link #BYPASS}: ni romper, ni poner, ni
 * cubos, ni abrir o pisar lo que ya está puesto, y las explosiones no le quitan bloques. Al terminar queda libre.
 */
public final class SiteGuard implements Listener {
    static final String KEY = "project.site-protected";
    static final String BYPASS = "rpgrollstructures.bypass";

    private final ProjectService projects;
    private final LangManager lang;

    public SiteGuard(ProjectService projects, LangManager lang) {
        this.projects = projects;
        this.lang = lang;
    }

    private boolean onSite(Block b) {
        return b != null && projects.siteAt(b.getWorld().getName(), b.getX(), b.getY(), b.getZ()).isPresent();
    }

    /** ¿Se niega? Con {@code tell}, avisa al jugador. */
    private boolean deny(Player p, Block b, boolean tell) {
        if (p.hasPermission(BYPASS) || !onSite(b)) {
            return false;
        }
        if (tell) {
            lang.send(p, KEY);
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (deny(e.getPlayer(), e.getBlock(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (deny(e.getPlayer(), e.getBlockPlaced(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (deny(e.getPlayer(), e.getBlock(), true)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (deny(e.getPlayer(), e.getBlock(), true)) {
            e.setCancelled(true);
        }
    }

    /** Clic derecho (cofres, puertas, camas...) y pisar (placas, cultivos). El mensaje, una vez por clic. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.PHYSICAL) {
            return;
        }
        boolean tell = e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getHand() == EquipmentSlot.HAND;
        if (deny(e.getPlayer(), e.getClickedBlock(), tell)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        spare(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        spare(e.blockList());
    }

    private void spare(List<Block> blocks) {
        blocks.removeIf(this::onSite);
    }
}
