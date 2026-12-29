package com.sack.rpgroll.vehicles.drive;

/**
 * La forma de un hoyo a cielo abierto: un rectángulo delante de donde aparca la máquina, que baja por capas, con una rampa en el centro para salir.
 *
 * @param x     la columna en la que aparca; {@code z}, igual
 * @param sin   hacia dónde mira: 1, 0 o -1
 * @param start a cuántos bloques de ella empieza
 * @param half  lo que se abre a cada lado; {@code ramp}, lo mismo de la rampa
 * @param depth cuántas capas baja
 * @param slope bloques que avanza la rampa por cada uno que baja
 */
public record Quarry(int x, int z, int sin, int cos, int start, int length, int half, int ramp, int depth, int slope) {
    /** El que sale de una zona encargada a una máquina de esas medidas. */
    public static Quarry of(Fan zone, int depth, double width, double length) {
        double rad = Math.toRadians(zone.yaw());
        return new Quarry((int) Math.floor(zone.x()), (int) Math.floor(zone.z()), (int) Math.round(Math.sin(rad)), (int) Math.round(Math.cos(rad)), start(length), zone.length(),
                zone.lanes() * zone.width() / 2, (int) Math.floor(.5 + (width + length) / 4), depth, slope(width, length));
    }

    /** A cuántos bloques del centro de la máquina empieza el hoyo, para no quitarle el suelo. */
    public static int start(double length) { return (int) Math.ceil(length / 2) + 1; }

    /** Girando en cualquier sitio de la rampa, solo puede tener debajo un escalón. */
    private static int slope(double width, double length) { return Math.max(2, (int) Math.floor(.5 + Math.hypot(width, length) / 2)); }

    /** Lo más hondo que puede ser con ese largo: la rampa llega al fondo y aún cabe la máquina. */
    public static int deepest(int zone, double width, double length) { return Math.max(1, (zone - (int) Math.ceil(length) - 1) / slope(width, length)); }

    private int wide() { return half * 2 + 1; }

    public int columns() { return length * wide(); }

    public int x(int column) { return x - sin * (start + column / wide()) - cos * (column % wide() - half); }

    public int z(int column) { return z + cos * (start + column / wide()) - sin * (column % wide() - half); }

    /** La columna que está en esa x y z, o -1 si queda fuera. */
    public int at(int bx, int bz) {
        int dx = bx - x, dz = bz - z, row = dz * cos - dx * sin - start, side = -dx * cos - dz * sin;
        return row < 0 || row >= length || Math.abs(side) > half ? -1 : row * wide() + side + half;
    }

    /** Si en esa columna se quita la capa {@code layer}: 1 es la primera bajo el suelo, y de 0 hacia abajo, lo que sobresale. */
    public boolean digs(int column, int layer) {
        return layer <= depth && (Math.abs(column % wide() - half) > ramp || layer <= column / wide() / slope);
    }
}
