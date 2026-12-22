package com.sack.rpgroll.cooking.crop;

/** El clima de un bioma, en los tramos que entienden los cultivos. */
public record Climate(Heat heat, Damp damp) {

    public enum Heat { COLD, TEMPERATE, WARM }

    public enum Damp { DRY, NORMAL, HUMID }

    /** Con la temperatura y la humedad que da el servidor: una llanura es 0,8 y 0,4; un desierto, 2 y 0. */
    public static Climate of(double temperature, double humidity) {
        // Llegan como float: 0,3f pasa un pelo de 0,3.
        double t = Math.round(temperature * 1000) / 1000.0;
        double h = Math.round(humidity * 1000) / 1000.0;
        return new Climate(t < 0.3 ? Heat.COLD : t <= 0.9 ? Heat.TEMPERATE : Heat.WARM,
                h <= 0.3 ? Damp.DRY : h < 0.85 ? Damp.NORMAL : Damp.HUMID);
    }
}
