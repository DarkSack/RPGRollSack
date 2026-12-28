package com.sack.rpgroll.vehicles.vehicle;

import com.sack.rpgroll.vehicles.drive.Fan;

/**
 * El encargo de una perforadora: la zona, desde qué altura y por qué galería va. Se guarda con la máquina.
 *
 * @param on falso = la zona está elegida, pero nadie la trabaja
 */
public record MineJob(Fan zone, double y, int lane, boolean on) {
    public boolean done() { return lane >= zone.lanes(); }

    MineJob next() { return new MineJob(zone, y, lane + 1, on); }

    String text() {
        return zone.x() + "," + y + "," + zone.z() + "," + zone.yaw() + "," + zone.length() + "," + zone.lanes() + "," + zone.width() + "," + lane + "," + on;
    }

    static MineJob of(String text) {
        String[] n = text == null ? new String[0] : text.split(",");
        if (n.length != 9) return null;
        return new MineJob(new Fan(Double.parseDouble(n[0]), Double.parseDouble(n[2]), Float.parseFloat(n[3]), Integer.parseInt(n[4]), Integer.parseInt(n[5]),
                Integer.parseInt(n[6])), Double.parseDouble(n[1]), Integer.parseInt(n[7]), Boolean.parseBoolean(n[8]));
    }
}
