package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.RPGContent;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.List;
import java.util.Set;

/**
 * Un rasgo pasivo de {@code traits/*.yml}, para cualquier criatura. Todo menos
 * {@code id} es opcional y se puede combinar; una parte que falta es {@code null}
 * (o vacía) y no hace nada.
 */
public record TraitDefinition(
        String id,
        Set<DamageCause> immuneTo,
        List<String> effects,
        boolean silent,
        FuseSound fuseSound,
        Leap leap,
        Hide hide,
        double reflectProjectiles,
        Blink blink,
        Regen regen,
        Trail trail) implements RPGContent {

    /** Sonido propio en los últimos {@code lastTicks} de la mecha de un creeper. */
    public record FuseSound(String sound, float volume, float pitch, int lastTicks) {
    }

    /** Salta obstáculos al perseguir, mientras el objetivo esté a más de {@code minDistance} bloques. */
    public record Leap(double height, double push, double minDistance) {
    }

    /** Escondido sobre esos bloques (material o {@code #etiqueta}) mientras no tiene objetivo. */
    public record Hide(List<String> onBlocks, String animation, Particle particle, Material particleBlock) {
    }

    /** Teletransporte corto al recibir un proyectil. */
    public record Blink(int minDistance, int maxDistance, Particle particle, int particleCount, int tries) {
    }

    /** Cura por segundo; con {@code tag}, solo en zonas con esa etiqueta de contexto. */
    public record Regen(String tag, double healthPerSecond) {
    }

    /** Partículas al moverse. */
    public record Trail(Particle particle, int count) {
    }

    /** ¿Necesita pasar por el ticker? */
    public boolean periodic() {
        return fuseSound != null || leap != null || hide != null || regen != null || trail != null;
    }

}
