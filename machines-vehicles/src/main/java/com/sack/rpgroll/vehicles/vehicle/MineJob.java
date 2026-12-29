package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.Fan;

/**
 * El encargo de una máquina que lleva un trabajador. Se guarda con ella.
 *
 * @param y     desde qué altura
 * @param lane  por qué galería va o, si es un hoyo, cuántas capas lleva hechas
 * @param depth cuántas capas baja un hoyo; 0 si no lo es
 * @param on falso = la zona está elegida, pero nadie la trabaja
 */
public record MineJob(Fan zone, double y, int lane, int depth, boolean on) {
    public boolean done() { return lane >= (depth > 0 ? depth : zone.lanes()); }

    MineJob at(int lane) { return new MineJob(zone, y, lane, depth, on); }

    MineJob on(boolean on) { return new MineJob(zone, y, lane, depth, on); }

    String text() {
        return zone.x() + "," + y + "," + zone.z() + "," + zone.yaw() + "," + zone.length() + "," + zone.lanes() + "," + zone.width() + "," + lane + "," + on + "," + depth;
    }

    static MineJob of(String text) {
        String[] n = text == null ? new String[0] : text.split(",");
        if (n.length < 9) return null;
        return new MineJob(new Fan(Double.parseDouble(n[0]), Double.parseDouble(n[2]), Float.parseFloat(n[3]), Integer.parseInt(n[4]), Integer.parseInt(n[5]),
                Integer.parseInt(n[6])), Double.parseDouble(n[1]), Integer.parseInt(n[7]), n.length > 9 ? Integer.parseInt(n[9]) : 0, Boolean.parseBoolean(n[8]));
    }
}
