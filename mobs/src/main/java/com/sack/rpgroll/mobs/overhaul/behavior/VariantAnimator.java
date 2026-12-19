package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Sheep;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Cada 2 ticks, solo para variantes con modelo puesto: la criatura es invisible, así que su
 * mecha no se ve y la enseña el modelo con su animación {@code fuse}; una oveja esquilada, con
 * {@code sheared}; y los rasgos pueden pedir la suya. Un modelo que no trae la animación sigue con reposo y andar.
 */
public final class VariantAnimator implements Runnable {

    static final String FUSE = "fuse";
    static final String SHEARED = "sheared";

    private final VariantRuntime runtime;
    private final TraitEngine traits;
    private final Map<UUID, String> playing = new HashMap<>();
    private final Map<UUID, Integer> fuses = new HashMap<>();

    public VariantAnimator(VariantRuntime runtime, TraitEngine traits) {
        this.runtime = runtime;
        this.traits = traits;
    }

    @Override
    public void run() {

        playing.keySet().retainAll(runtime.modeled());
        fuses.keySet().retainAll(runtime.modeled());

        for (UUID id : List.copyOf(runtime.modeled())) {
            if (Bukkit.getEntity(id) instanceof LivingEntity entity && !entity.isDead()) {
                runtime.variantOf(entity).ifPresent(variant -> show(entity, variant));
            }
        }
    }

    /** La mecha sube mientras va a explotar; si el objetivo se aleja, baja. */
    private boolean burning(LivingEntity entity) {
        if (!(entity instanceof Creeper creeper)) {
            return false;
        }
        int now = creeper.getFuseTicks();
        Integer before = fuses.put(entity.getUniqueId(), now);
        return now > 0 && (before == null || now >= before);
    }

    private void show(LivingEntity entity, VariantDefinition variant) {

        boolean fuse = burning(entity);
        String wanted = fuse ? variant.rules().animation(FUSE) : traits.animation(entity, variant);
        if (wanted == null && entity instanceof Sheep sheep && sheep.isSheared()) {
            wanted = variant.rules().animation(SHEARED);
        }
        String current = wanted == null ? playing.remove(entity.getUniqueId())
                : playing.put(entity.getUniqueId(), wanted);
        if (Objects.equals(current, wanted)) {
            return;
        }
        if (current != null) {
            ModelsIntegration.stop(entity);
        }
        if (wanted != null) {
            ModelsIntegration.overlay(entity, wanted, !fuse && !traits.hiding().once(entity));
        }
    }

}
