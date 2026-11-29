package com.sack.rpgroll.traps.display;

import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.item.ItemModels;
import com.sack.rpgroll.traps.item.TrapItemConfig;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapListener;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modelo 3D visible sobre cada trampa colocada que tiene {@code model:}: un item_display no persistente
 * (se recrea al cargar el chunk) que se revela al disparar y vuelve a la pose de reposo al rearmar.
 * Solo trampas de punto; las de zona no tienen un sitio claro donde ponerlo.
 */
public final class TrapDetailDisplays implements Listener, PlacedTrapListener {

    private static final int REVEAL_TICKS = 20;

    private final Plugin plugin;
    private final PlacedTrapManager placedTraps;
    private final Map<String, ItemDisplay> displays = new ConcurrentHashMap<>();

    public TrapDetailDisplays(Plugin plugin, PlacedTrapManager placedTraps) {
        this.plugin = plugin;
        this.placedTraps = placedTraps;
    }

    /** Crea los de los chunks ya cargados (al arrancar). */
    public void spawnLoaded() {
        for (PlacedTrap placed : placedTraps.getAll()) {
            spawn(placed);
        }
    }

    public void removeAll() {
        displays.values().forEach(d -> {
            if (d.isValid()) {
                d.remove();
            }
        });
        displays.clear();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (PlacedTrap placed : placedTraps.inChunk(event.getWorld().getName(), event.getChunk().getX(),
                event.getChunk().getZ())) {
            spawn(placed);
        }
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        for (PlacedTrap placed : placedTraps.inChunk(event.getWorld().getName(), event.getChunk().getX(),
                event.getChunk().getZ())) {
            // inChunk incluye las trampas cuyo radio llega al chunk: solo se quitan las que están en él.
            if (placed.x() >> 4 == event.getChunk().getX() && placed.z() >> 4 == event.getChunk().getZ()) {
                remove(placed.placementId());
            }
        }
    }

    @Override
    public void onAdded(PlacedTrap placed) {
        spawn(placed);
    }

    @Override
    public void onRemoved(PlacedTrap placed) {
        remove(placed.placementId());
    }

    @Override
    public void onStateChanged(PlacedTrap old, PlacedTrap now) {

        ItemDisplay display = displays.get(now.placementId());
        TrapItemConfig config = TrapItemConfig.of(now.trapId()).orElse(TrapItemConfig.none());

        if (display == null) {
            return;
        }

        if (now.state() == TrapState.TRIGGERED) {
            pose(display, TrapDetailPose.revealed());
        } else if (now.state() == TrapState.ARMED) {
            // Si rearma en el mismo tick del disparo, deja que se vea el revelado antes de volver.
            long delay = old.state() == TrapState.TRIGGERED ? REVEAL_TICKS : 0L;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (display.isValid() && placedTraps.get(now.placementId())
                        .map(p -> p.state() == TrapState.ARMED).orElse(false)) {
                    pose(display, TrapDetailPose.armed(config));
                }
            }, delay);
        }
    }

    private void spawn(PlacedTrap placed) {

        NamespacedKey model = ItemModels.get("trap", placed.trapId());
        World world = Bukkit.getWorld(placed.world());

        if (model == null || placed.isZone() || world == null || displays.containsKey(placed.placementId())
                || !world.isChunkLoaded(placed.x() >> 4, placed.z() >> 4)) {
            return;
        }

        TrapItemConfig config = TrapItemConfig.of(placed.trapId()).orElse(TrapItemConfig.none());
        TrapDetailPose pose = placed.state() == TrapState.ARMED ? TrapDetailPose.armed(config)
                : TrapDetailPose.revealed();

        Location at = new Location(world, placed.x() + 0.5, placed.y() + 1.0, placed.z() + 0.5);
        ItemDisplay display = (ItemDisplay) world.spawnEntity(at, EntityType.ITEM_DISPLAY);

        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> meta.setItemModel(model));
        display.setItemStack(stack);
        display.setPersistent(false);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        display.setTeleportDuration(0);
        pose(display, pose);
        displays.put(placed.placementId(), display);
    }

    private void remove(String placementId) {
        ItemDisplay display = displays.remove(placementId);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    private void pose(ItemDisplay display, TrapDetailPose pose) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(REVEAL_TICKS);
        // Cuaternión unidad (0,0,0,1): uno a cero no pinta nada.
        display.setTransformation(new Transformation(new Vector3f(0f, (float) pose.translationY(), 0f),
                new Quaternionf(0, 0, 0, 1), new Vector3f((float) pose.scale()), new Quaternionf(0, 0, 0, 1)));
    }
}
