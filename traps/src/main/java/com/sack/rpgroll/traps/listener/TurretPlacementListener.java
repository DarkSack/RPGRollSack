package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.gui.turret.CameraMonitorGUI;
import com.sack.rpgroll.traps.turret.CameraMount;
import com.sack.rpgroll.traps.turret.CameraView;
import com.sack.rpgroll.traps.turret.PlacedTurret;
import com.sack.rpgroll.traps.turret.PlacedTurretManager;
import com.sack.rpgroll.traps.turret.TurretDefinition;
import com.sack.rpgroll.traps.turret.TurretEngine;
import com.sack.rpgroll.traps.turret.TurretItem;
import com.sack.rpgroll.traps.turret.TurretManager;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;
import com.sack.rpgroll.traps.gui.turret.TurretAmmoGUI;
import com.sack.rpgroll.traps.turret.TurretAccess;
import com.sack.rpgroll.traps.turret.TurretTargeting;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Optional;

/**
 * Deja colocar y retirar torretas como si fueran un bloque más.
 * <p>
 * Colocar el ítem registra la torreta con quien la puso como dueño; romper
 * el bloque la retira y devuelve el ítem, <b>solo</b> a ese dueño o a un
 * admin. Sin esa restricción cualquiera podría levantar la defensa ajena,
 * que es justo lo que una torreta debería impedir.
 */
public class TurretPlacementListener implements Listener {

    private final Plugin plugin;
    private final TurretManager turretManager;
    private final PlacedTurretManager placedTurretManager;
    private final TurretEngine turretEngine;
    private final com.sack.rpgroll.traps.ammo.AmmoManager ammoManager;
    private final LangManager lang;
    private final CameraView cameraView;
    private final com.sack.rpgroll.gui.ChatPromptManager chatPrompts;

    public TurretPlacementListener(Plugin plugin, TurretManager turretManager,
            PlacedTurretManager placedTurretManager, TurretEngine turretEngine, com.sack.rpgroll.traps.ammo.AmmoManager ammoManager, LangManager lang,
            CameraView cameraView, com.sack.rpgroll.gui.ChatPromptManager chatPrompts) {
        this.cameraView = cameraView;
        this.chatPrompts = chatPrompts;
        this.plugin = plugin;
        this.turretManager = turretManager;
        this.placedTurretManager = placedTurretManager;
        this.turretEngine = turretEngine;
        this.ammoManager = ammoManager;
        this.lang = lang;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceCheck(BlockPlaceEvent event) {

        String turretId = TurretItem.turretIdOf(plugin, event.getItemInHand());

        if (turretId != null && turretManager.get(turretId).isEmpty()) {
            // El ítem sobrevivió a que se borrara su definición: mejor no
            // dejar un bloque que nunca va a disparar.
            event.setCancelled(true);
            lang.send(event.getPlayer(), "admin.turret.not_found", "id", turretId);
            return;
        }

        // Una cámara se cuelga de una pared o del techo, no se deja en el suelo.
        if (turretId != null && isCamera(turretId) && CameraMount.fromFace(faceOf(event)) == null) {
            event.setCancelled(true);
            lang.send(event.getPlayer(), "camera.needs_wall");
        }
    }

    /** En MONITOR: si otro plugin cancela la colocación después, no queda una torreta sin bloque. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {

        String turretId = TurretItem.turretIdOf(plugin, event.getItemInHand());

        if (turretId == null) {
            return;
        }

        Optional<TurretDefinition> definition = turretManager.get(turretId);

        if (definition.isEmpty()) {
            return;
        }

        // De una pared mira hacia fuera del muro; del techo (y todo lo demás), hacia quien la puso.
        CameraMount mount = isCamera(turretId) ? CameraMount.fromFace(faceOf(event)) : null;
        float yaw = mount == CameraMount.WALL ? CameraMount.yawAwayFrom(faceOf(event))
                : CameraView.facing(event.getPlayer().getYaw());

        // Arranca con lo que diga su definición; el dueño lo ajusta después
        // desde la GUI.
        PlacedTurret placed = placedTurretManager.add(
                turretId, event.getBlock().getLocation(), event.getPlayer().getUniqueId(),
                TurretTargeting.defaultsFor(definition.get()), yaw, mount);

        lang.send(event.getPlayer(), CameraView.textKey(definition.get().impact().type(), "placed_by_item"),
                "id", turretId, "placementId", placed.placementId());
    }

    /**
     * Las cabezas ya no se guardan con el mundo (se crean al cargar la zona). Las que guardó una
     * versión anterior, además descentradas, sobran: sin esto quedarían quietas junto a la nueva.
     */
    @EventHandler
    public void onEntitiesLoad(org.bukkit.event.world.EntitiesLoadEvent event) {

        org.bukkit.NamespacedKey placementKey = new org.bukkit.NamespacedKey(plugin, "turret-placement");

        for (org.bukkit.entity.Entity entity : event.getEntities()) {
            if (entity instanceof org.bukkit.entity.ItemDisplay && entity.isPersistent()
                    && entity.getPersistentDataContainer().has(placementKey)) {
                entity.remove();
            }
        }
    }

    /**
     * Una cámara o un monitor sueltos van en un bloque de barrera, que en supervivencia no se rompe:
     * un golpe lo rompe como un bloque normal, con la protección del terreno y las mismas reglas de
     * dueño (onBreakCheck/onBreak lo reciben igual).
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onHitBarrier(PlayerInteractEvent event) {

        Block block = event.getClickedBlock();

        if (event.getAction() != Action.LEFT_CLICK_BLOCK || block == null || block.getType() != org.bukkit.Material.BARRIER
                || event.getHand() != EquipmentSlot.HAND || turretAt(block.getLocation()) == null) {
            return;
        }

        event.setCancelled(true);
        BlockBreakEvent breaking = new BlockBreakEvent(block, event.getPlayer());
        plugin.getServer().getPluginManager().callEvent(breaking);

        if (!breaking.isCancelled()) {
            block.setType(org.bukkit.Material.AIR);
        }
    }

    /** El monitor de bolsillo: clic derecho (al aire o a un bloque) abre la lista de cámaras. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUsePortableMonitor(PlayerInteractEvent event) {

        if ((event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || event.getHand() != EquipmentSlot.HAND
                || !com.sack.rpgroll.traps.turret.PortableMonitor.is(plugin, event.getItem())) {
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();

        if (!cameraView.isWatching(player) && !cameraView.inCombat(player)) {
            new CameraMonitorGUI(player, turretManager, placedTurretManager, cameraView, lang,
                    camera -> rename(player, camera)).open();
        }
    }

    /** La munición solo se carga en torretas: en la mano no se lanza ni enciende fuego (frasco, carga ígnea). */
    @EventHandler(priority = EventPriority.LOW)
    public void onUseAmmo(PlayerInteractEvent event) {

        if ((event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)
                && com.sack.rpgroll.traps.ammo.AmmoItem.ammoIdOf(plugin, event.getItem()) != null) {
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            event.getPlayer().updateInventory(); // el cliente ya la dio por gastada
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        // Con el monitor de bolsillo en la mano manda él, aunque se pinche una torreta.
        if (com.sack.rpgroll.traps.turret.PortableMonitor.is(plugin, event.getItem())) {
            return;
        }

        // Mirando por una cámara se está dentro de su bloque: el clic le llega a ella y no pide nada.
        if (cameraView.isWatching(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        PlacedTurret placed = turretAt(event.getClickedBlock().getLocation());

        if (placed == null) {
            return;
        }

        // Es una torreta: nunca se coloca un bloque encima ni se abre otra cosa.
        event.setCancelled(true);

        Player player = event.getPlayer();
        String kind = turretManager.get(placed.turretId()).map(definition -> definition.impact().type()).orElse("");

        // Un monitor lo usa cualquiera: cada cual ve solo sus cámaras y las de su equipo.
        if (CameraView.MONITOR.equals(kind)) {
            if (!cameraView.inCombat(player)) {
                new CameraMonitorGUI(player, turretManager, placedTurretManager, cameraView, lang,
                    camera -> rename(player, camera)).open();
            }
            return;
        }

        if (!TurretAccess.canManage(player, placed)) {
            lang.send(player, CameraView.textKey(kind, "no_access"));
            return;
        }

        if (CameraView.CAMERA.equals(kind)) {

            // Agachado, su dueño le pone nombre (solo él, aunque el equipo pueda mirarla); de pie se mira por ella.
            if (player.isSneaking() && player.getUniqueId().equals(placed.owner())) {
                rename(player, placed);
            } else {
                cameraView.watch(player, placed);
            }

            return;
        }

        new TurretAmmoGUI(plugin, placedTurretManager, ammoManager, lang, placed.placementId()).open(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakCheck(BlockBreakEvent event) {

        PlacedTurret placed = turretAt(event.getBlock().getLocation());

        // Una máquina (la cantera) no retira torretas: se la salta.
        if (placed != null && event instanceof MachineBreakEvent) {
            event.setCancelled(true);
            return;
        }

        if (placed != null && !canRemove(event.getPlayer(), placed)) {
            event.setCancelled(true);
            lang.send(event.getPlayer(), CameraView.textKey(kindOf(placed), "not_owner"));
        }
    }

    /**
     * En MONITOR, cuando ya nadie la cancela: se retira y se devuelve el ítem
     * de la torreta, y solo ese. Antes soltaba además el bloque base (un
     * bloque de diamante en la de vigilancia, uno de esmeralda en la de
     * curación): colocar y romper era un duplicador.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {

        Location broken = event.getBlock().getLocation();
        PlacedTurret placed = turretAt(broken);

        if (placed == null) {
            return;
        }

        Player player = event.getPlayer();
        event.setDropItems(false);
        event.setExpToDrop(0);

        // Primero se cierra su cofre si alguien lo mira (el cierre guarda el stock), y la munición
        // cargada vuelve como ítems: antes se borraba con la torreta.
        TurretAmmoGUI.closeFor(placed.placementId());
        Location dropAt = broken.clone().add(0.5, 0.5, 0.5);
        placedTurretManager.get(placed.placementId()).ifPresent(current ->
                current.ammo().forEach((ammoId, amount) -> ammoManager.get(ammoId).ifPresent(ammo -> {
                    int remaining = amount;
                    while (remaining > 0) {
                        int batch = Math.min(remaining, ammo.icon().getMaxStackSize());
                        broken.getWorld().dropItemNaturally(dropAt,
                                com.sack.rpgroll.traps.ammo.AmmoItem.create(plugin, ammo, lang, batch));
                        remaining -= batch;
                    }
                })));

        turretEngine.despawnVisual(placed.placementId());
        placedTurretManager.remove(placed.placementId());

        // Se devuelve el ítem para poder reubicarla, en vez de perderla.
        turretManager.get(placed.turretId()).ifPresent(definition -> {
            ItemStack item = TurretItem.create(plugin, definition, lang, 1);
            broken.getWorld().dropItemNaturally(broken.add(0.5, 0.5, 0.5), item);
        });

        lang.send(player, CameraView.textKey(kindOf(placed), "removed_by_break"), "placementId", placed.placementId());
    }

    // El bloque de una torreta solo sale rompiéndolo su dueño: una explosión
    // lo soltaba como bloque normal y dejaba la torreta registrada en el aire,
    // y un pistón lo sacaba de su sitio (romperlo allí daba el bloque, y luego
    // romper lo que se pusiera en el hueco devolvía también la torreta).

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isTurret);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isTurret);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (anyTurret(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (anyTurret(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (isTurret(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    /** Le pide al dueño el nombre de su cámara por el chat. */
    private void rename(Player player, PlacedTurret camera) {
        chatPrompts.promptKey(player, "camera.prompt_name", answer -> {
            String name = CameraView.cleanName(answer);
            placedTurretManager.setName(camera.placementId(), name);
            lang.send(player, name == null ? "camera.bad_name" : "camera.named", "name", name);
        });
    }

    private String kindOf(PlacedTurret placed) {
        return turretManager.get(placed.turretId()).map(d -> d.impact().type()).orElse(null);
    }

    private boolean isCamera(String turretId) {
        return turretManager.get(turretId).map(d -> CameraView.CAMERA.equals(d.impact().type())).orElse(false);
    }

    /** Hacia dónde quedó el bloque nuevo respecto al que se pinchó (DOWN = colgado del techo). */
    private static org.bukkit.block.BlockFace faceOf(BlockPlaceEvent event) {
        return event.getBlockAgainst().getFace(event.getBlock());
    }

    private boolean isTurret(Block block) {
        return turretAt(block.getLocation()) != null;
    }

    private boolean anyTurret(List<Block> blocks) {
        return !placedTurretManager.getAll().isEmpty() && blocks.stream().anyMatch(this::isTurret);
    }

    private PlacedTurret turretAt(Location location) {
        return placedTurretManager.getAll().stream()
                .filter(candidate -> sameBlock(candidate, location))
                .findFirst()
                .orElse(null);
    }

    private boolean sameBlock(PlacedTurret placed, Location location) {
        return placed.world().equals(location.getWorld().getName())
                && placed.x() == location.getBlockX()
                && placed.y() == location.getBlockY()
                && placed.z() == location.getBlockZ();
    }

    /**
     * Retirar exige lo mismo que reabastecer: dueño, su team/guild, o admin.
     * Sin dueño registrado (colocada por comando) solo la saca un admin.
     */
    private boolean canRemove(Player player, PlacedTurret placed) {
        return TurretAccess.canManage(player, placed);
    }

}
