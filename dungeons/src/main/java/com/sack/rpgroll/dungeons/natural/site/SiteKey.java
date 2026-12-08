package com.sack.rpgroll.dungeons.natural.site;

import org.bukkit.util.BoundingBox;

import java.util.Optional;
import java.util.UUID;

/** Una ruina concreta del mundo: su mundo y la esquina mínima de su caja. */
public record SiteKey(UUID world, int minX, int minY, int minZ) {

    public static SiteKey of(UUID world, BoundingBox box) {
        return new SiteKey(world, (int) Math.floor(box.getMinX()), (int) Math.floor(box.getMinY()),
                (int) Math.floor(box.getMinZ()));
    }

    /** {@code <uuid>:<x>,<y>,<z>} */
    public String asString() {
        return world + ":" + minX + "," + minY + "," + minZ;
    }

    public static Optional<SiteKey> parse(String raw) {
        try {
            int colon = raw.indexOf(':');
            String[] xyz = raw.substring(colon + 1).split(",");
            if (colon < 0 || xyz.length != 3) {
                return Optional.empty();
            }
            return Optional.of(new SiteKey(UUID.fromString(raw.substring(0, colon)), Integer.parseInt(xyz[0]),
                    Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
