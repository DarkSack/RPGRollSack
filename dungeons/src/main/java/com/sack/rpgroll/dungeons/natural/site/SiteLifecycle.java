package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition;

/** Cuándo despierta y cuándo se duerme una ruina. Reglas puras, sin servidor. */
final class SiteLifecycle {

    /** Sin nadie cerca durante este tiempo, el sitio se duerme. */
    static final long SLEEP_AFTER_MILLIS = 60_000;
    /** Bloques alrededor de la caja que todavía cuentan como «cerca». */
    static final int NEARBY_MARGIN = 16;

    private SiteLifecycle() {
    }

    /** @param record null si nunca la visitó nadie */
    static boolean canWake(SiteRecord record, NaturalDefinition n, boolean live, long now) {
        if (!live) {
            return false;
        }
        if (record == null || !record.cleared()) {
            return true;
        }
        return n.respawnMillis() >= 0 && now - record.clearedAt() >= n.respawnMillis();
    }

    static boolean shouldSleep(long lastSeenNearby, long now) {
        return now - lastSeenNearby >= SLEEP_AFTER_MILLIS;
    }
}
