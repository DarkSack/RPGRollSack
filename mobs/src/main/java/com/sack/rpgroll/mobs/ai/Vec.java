package com.sack.rpgroll.mobs.ai;

/** Un punto. Los ángulos van en grados sobre el plano: 0 es +x y 90 es +z. */
public record Vec(double x, double y, double z) {

    public double distance(Vec to) {
        return Math.sqrt((x - to.x) * (x - to.x) + (y - to.y) * (y - to.y) + (z - to.z) * (z - to.z));
    }

    /** Sin contar la altura. */
    public double flat(Vec to) {
        return Math.hypot(x - to.x, z - to.z);
    }

    public double angleTo(Vec to) {
        return Math.toDegrees(Math.atan2(to.z - z, to.x - x));
    }

    /** A {@code distance} de aquí en esa dirección, a la misma altura. */
    public Vec polar(double degrees, double distance) {
        double radians = Math.toRadians(degrees);
        return new Vec(x + Math.cos(radians) * distance, y, z + Math.sin(radians) * distance);
    }

    /** ¿Quien está aquí mirando a {@code yaw} (el del juego) tiene {@code to} en un cono de {@code degrees}? */
    public boolean faces(double yaw, Vec to, double degrees) {
        return flat(to) < 0.01 || Math.abs(turn(yaw + 90, angleTo(to))) <= degrees / 2;
    }

    /** De un ángulo a otro por el lado corto: de -180 a 180. */
    static double turn(double from, double to) {
        double turn = (to - from) % 360;
        return turn > 180 ? turn - 360 : turn < -180 ? turn + 360 : turn;
    }

}
