package com.sack.rpgroll.traps.display;

import com.sack.rpgroll.traps.item.TrapItemConfig;

/** Escala y altura de la base del modelo (sobre la cara superior del bloque) del detalle de una trampa colocada. */
public record TrapDetailPose(double scale, double yOffset) {

    /** Pose de reposo; con {@code detail-full} es ya la revelada. */
    public static TrapDetailPose armed(TrapItemConfig config) {
        return config.detailFull() ? revealed() : new TrapDetailPose(config.detailScale(), config.detailYOffset());
    }

    public static TrapDetailPose revealed() {
        return new TrapDetailPose(1.0, 0.0);
    }

    /** El item_display sin transformación dibuja el modelo centrado en la entidad: se sube media escala. */
    public double translationY() {
        return yOffset + 0.5 * scale;
    }
}
