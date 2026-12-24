package com.sack.rpgroll.mobs.parts;

import java.util.List;

/** La vida de las partes que se rompen, y cuánto protegen a la criatura. */
public final class Coat {

    private static final double THROUGH = 0.2;

    private final List<PartDefinition> parts;
    private final double[] health;
    /** Cuándo se rompió la última. */
    private long lastBreak;

    /** @param parts la definición de cada parte, una por criatura y en orden */
    public Coat(List<PartDefinition> parts) {
        this.parts = List.copyOf(parts);
        this.health = new double[parts.size()];
        mend();
    }

    private void mend() {
        for (int i = 0; i < health.length; i++) {
            health[i] = parts.get(i).health();
        }
    }

    /** @return true si se rompe con este golpe */
    public boolean hurt(int part, double damage, long now) {
        if (!breakable(part) || !whole(part, now)) {
            return false;
        }
        health[part] -= damage;
        if (health[part] > 0) {
            return false;
        }
        lastBreak = now;
        return true;
    }

    private boolean breakable(int part) {
        return parts.get(part).health() > 0;
    }

    /** ¿Sigue ahí? Las que no se rompen, siempre. */
    public boolean whole(int part, long now) {
        if (!breakable(part) || health[part] > 0) {
            return true;
        }
        if (now - lastBreak >= parts.get(part).respawnMillis()) {
            mend();
            return true;
        }
        return false;
    }

    /** Por cuánto se multiplica el daño que recibe la criatura. */
    public double factor(long now) {
        for (int i = 0; i < health.length; i++) {
            if (breakable(i) && parts.get(i).armor() && whole(i, now)) {
                return THROUGH;
            }
        }
        return 1;
    }

}
