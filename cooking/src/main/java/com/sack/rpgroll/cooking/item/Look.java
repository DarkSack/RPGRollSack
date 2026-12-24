package com.sack.rpgroll.cooking.item;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Cómo se ve un ítem apoyado en algo.
 *
 * @param solid si es un modelo que se tiene de pie, o un icono plano que hay que tumbar
 */
public record Look(ItemStack item, boolean solid) {

    private static final float FLAT = 0.6f;

    /** La postura para que descanse en ese punto, contado desde la entidad. */
    public Transformation pose(float x, float y, float z, float scale) {
        return solid
                ? new Transformation(new Vector3f(x, y + scale / 2, z), new AxisAngle4f(), new Vector3f(scale), new AxisAngle4f())
                : new Transformation(new Vector3f(x, y + 0.02f, z), new AxisAngle4f((float) Math.toRadians(-90), 1, 0, 0),
                        new Vector3f(FLAT * scale), new AxisAngle4f());
    }
}
