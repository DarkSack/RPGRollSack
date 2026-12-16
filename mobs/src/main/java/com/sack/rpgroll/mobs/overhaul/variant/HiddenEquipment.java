package com.sack.rpgroll.mobs.overhaul.variant;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * La invisibilidad no tapa lo que la criatura lleva en la mano ni puesto: flotaría sobre su modelo. A quien la ve
 * se le dice que no lleva nada ({@code model.hide-equipment}). El equipo de verdad no se toca: lo usa, protege y
 * cae igual.
 * <p>
 * Siempre un tick después: el aviso de que un jugador empieza a verla, o de que cambió de equipo, llega antes que
 * el paquete del servidor, que volvería a enseñarlo.
 */
public final class HiddenEquipment implements Listener, Runnable {

    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private final VariantRuntime runtime;
    private final Consumer<Runnable> nextTick;
    private final Set<UUID> drawing = new HashSet<>();

    public HiddenEquipment(VariantRuntime runtime, Consumer<Runnable> nextTick) {
        this.runtime = runtime;
        this.nextTick = nextTick;
    }

    /** Le pusieron o le quitaron el modelo. */
    public void onModel(LivingEntity entity, boolean modeled) {
        nextTick.accept(() -> {
            if (modeled) {
                hide(entity, entity.getTrackedBy());
            } else if (entity.isValid() && !runtime.modeled().contains(entity.getUniqueId())) {
                send(entity, entity.getTrackedBy(), entity.getEquipment());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent event) {
        if (event.getEntity() instanceof LivingEntity entity && runtime.modeled().contains(entity.getUniqueId())) {
            nextTick.accept(() -> hide(entity, List.of(event.getPlayer())));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChange(EntityEquipmentChangedEvent event) {
        LivingEntity entity = event.getEntity();
        if (runtime.modeled().contains(entity.getUniqueId())) {
            nextTick.accept(() -> hide(entity, entity.getTrackedBy()));
        }
    }

    /**
     * Cada tick. Desde 26.3, al empezar a usar lo que lleva (tensar el arco) el servidor lo vuelve a enseñar, y no lo
     * avisa ningún evento.
     */
    @Override
    public void run() {
        drawing.retainAll(runtime.modeled());
        for (UUID id : runtime.modeled()) {
            if (Bukkit.getEntity(id) instanceof LivingEntity entity) {
                if (!entity.isHandRaised()) {
                    drawing.remove(id);
                } else if (drawing.add(id)) {
                    hide(entity, entity.getTrackedBy());
                }
            }
        }
    }

    private void hide(LivingEntity entity, Collection<Player> viewers) {
        if (entity.isValid() && runtime.modeled().contains(entity.getUniqueId())
                && runtime.variantOf(entity).filter(variant -> variant.rules().hideEquipment()).isPresent()) {
            send(entity, viewers, null);
        }
    }

    private static void send(LivingEntity entity, Collection<Player> viewers, EntityEquipment gear) {
        Map<EquipmentSlot, ItemStack> items = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : SLOTS) {
            items.put(slot, gear == null ? null : gear.getItem(slot));
        }
        viewers.forEach(player -> player.sendEquipmentChange(entity, items));
    }
}
