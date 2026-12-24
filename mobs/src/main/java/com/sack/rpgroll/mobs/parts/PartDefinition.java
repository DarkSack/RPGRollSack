package com.sack.rpgroll.mobs.parts;

import org.bukkit.util.Vector;

import java.util.List;

/**
 * Una parte del cuerpo de una criatura, o varias iguales ({@code parts:} en su archivo).
 *
 * @param count         cuántas, en {@link Follow#CHAIN}; en {@link Follow#FIXED}, una por punto de {@code at}
 * @param spacing       bloques entre una y otra, en cadena
 * @param at            dónde van, con la criatura mirando hacia +z: x a su izquierda, y arriba, z delante
 * @param damage        cuánto llega a la criatura de cada golpe a la parte
 * @param health        su propia vida; 0, no se rompe
 * @param armor         mientras quede una entera, la criatura recibe mucho menos daño
 * @param respawnMillis lo que tardan en volver, contado desde la última que se rompe
 */
public record PartDefinition(String id, String model, int count, Follow follow, double spacing, List<Vector> at,
        double damage, double health, boolean armor, long respawnMillis, double scale) {

    public enum Follow {
        /** Van detrás, por donde pasó la cabeza. */
        CHAIN,
        /** Pegadas al cuerpo. */
        FIXED
    }

    public PartDefinition {
        at = List.copyOf(at);
        count = follow == Follow.FIXED ? at.size() : Math.max(1, count);
        spacing = Math.clamp(spacing, 0.2, 6);
        damage = Math.max(0, damage);
        health = Math.max(0, health);
        scale = Math.clamp(scale, 0.1, 8);
    }

    PartDefinition count(int fewer) {
        return new PartDefinition(id, model, fewer, follow, spacing, follow == Follow.FIXED ? at.subList(0, fewer) : at,
                damage, health, armor, respawnMillis, scale);
    }

}
