package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Steerable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Cada 2 ticks, solo para variantes con modelo puesto: la criatura es invisible, así que su
 * mecha no se ve y la enseña el modelo con su animación {@code fuse}; una oveja esquilada, con
 * {@code sheared}; un armadillo asustado, con {@code rolled}; y los rasgos pueden pedir la suya. Un
 * modelo que no trae la animación sigue con reposo y andar.
 * También pinta la lana del color de la oveja y enseña al cliente el animal con silla, para poder montarlo.
 */
public final class VariantAnimator implements Runnable {

    static final String FUSE = "fuse";
    static final String SHEARED = "sheared";
    static final String ROLLED = "rolled";
    /** Un golpe da 20 ticks de gracia y FMM usa los primeros 11 para su destello rojo, que borra el tinte. */
    private static final int FLASH_OVER = 8;

    private final VariantRuntime runtime;
    private final TraitEngine traits;
    private final Map<UUID, String> playing = new HashMap<>();
    private final Map<UUID, Integer> fuses = new HashMap<>();
    private final Map<UUID, DyeColor> painted = new HashMap<>();

    public VariantAnimator(VariantRuntime runtime, TraitEngine traits) {
        this.runtime = runtime;
        this.traits = traits;
    }

    @Override
    public void run() {

        playing.keySet().retainAll(runtime.modeled());
        fuses.keySet().retainAll(runtime.modeled());
        painted.keySet().retainAll(runtime.modeled());

        for (UUID id : List.copyOf(runtime.modeled())) {
            if (Bukkit.getEntity(id) instanceof LivingEntity entity && !entity.isDead()) {
                runtime.variantOf(entity).ifPresent(variant -> {
                    show(entity, variant);
                    if (entity instanceof Sheep sheep) {
                        paint(sheep, variant);
                    }
                });
                if (entity instanceof Steerable mount && mount.hasSaddle()) {
                    ModelsIntegration.showMount(mount);
                }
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

    private void paint(Sheep sheep, VariantDefinition variant) {
        if (variant.rules().woolBones().isEmpty()) {
            return;
        }
        if (sheep.getNoDamageTicks() > FLASH_OVER) {
            painted.remove(sheep.getUniqueId());
        } else if (painted.put(sheep.getUniqueId(), sheep.getColor()) != sheep.getColor()) {
            ModelsIntegration.paint(sheep, variant.rules().woolBones(), sheep.getColor().getColor());
        }
    }

    private void show(LivingEntity entity, VariantDefinition variant) {

        boolean fuse = burning(entity);
        String wanted = fuse ? variant.rules().animation(FUSE) : traits.animation(entity, variant);
        if (wanted == null && entity instanceof Sheep sheep && sheep.isSheared()) {
            wanted = variant.rules().animation(SHEARED);
        }
        if (wanted == null && entity instanceof Armadillo armadillo && armadillo.getState() != Armadillo.State.IDLE) {
            wanted = variant.rules().animation(ROLLED);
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
