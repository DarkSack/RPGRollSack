package com.sack.rpgroll.cooking.crop;

/** Una planta puesta en el mundo. En un árbol ya crecido, cada fruta es una. */
public final class Plant {

    public final String crop;
    public int stage;
    /** Ticks a velocidad 1 que lleva en su etapa. */
    public double progress;
    /** Hora del mundo hasta la que se ha contado. */
    public long lastTick;
    /** Es una fruta que cuelga de su árbol. */
    public boolean fruit;
    /** Con abono de crecimiento, hasta la próxima cosecha. */
    public boolean boosted;
    /** Con abono de rendimiento, hasta la próxima cosecha. */
    public boolean rich;
    /** Con abono de calidad, hasta la próxima cosecha. */
    public boolean fine;
    /** Estaba en un invernadero la última vez que se miró: es lo que vale por el tiempo que pasó sin cargar. */
    public boolean sheltered;

    public Plant(String crop, long now) {
        this.crop = crop;
        this.lastTick = now;
    }

    public boolean ripe() {
        return stage >= Crop.RIPE;
    }

    @Override
    public String toString() {
        return crop + " " + stage + " +" + progress + " @" + lastTick + (fruit ? " fruta" : "") + (boosted ? " crecimiento" : "")
                + (rich ? " rendimiento" : "") + (fine ? " calidad" : "") + (sheltered ? " a cubierto" : "");
    }
}
