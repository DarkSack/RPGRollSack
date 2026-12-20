package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;

/**
 * Una criatura de {@code mobs/} no se convierte en otra vanilla: un zombi que se ahogaba perdía su definición, su
 * botín y su barra. Con {@code custom-data: {can-transform: true}} en su YAML sí lo hace, y deja de ser de RPGRoll.
 */
public class OwnMobTransformListener implements Listener {

    public static final String KEY = "can-transform";

    private final MobInstanceService instances;
    private final MobManager mobs;

    public OwnMobTransformListener(MobInstanceService instances, MobManager mobs) {
        this.instances = instances;
        this.mobs = mobs;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (event.getTransformReason() == TransformReason.SPLIT || !(event.getEntity() instanceof LivingEntity mob)) {
            return;
        }
        instances.getDefinitionId(mob).ifPresent(id -> event.setCancelled(mobs.get(id)
                .map(definition -> !Boolean.parseBoolean(definition.customData().get(KEY))).orElse(true)));
    }

    /** Cualquier criatura con modelo. Si el resultado lleva el suyo, vuelve a esconderse al ponérselo. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConverted(EntityTransformEvent event) {
        if (event.getEntity() instanceof LivingEntity from) {
            ModelsIntegration.revealConverted(from, event.getTransformedEntities());
        }
    }
}
