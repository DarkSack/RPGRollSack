package com.sack.rpgroll.vehicles.drive;

/** Velocidad y giro, por tick. Bloques y grados por segundo. */
public final class DriveMath {
    private static final double TICKS = 20;

    private DriveMath() {}

    /** @param throttle -1, 0 o 1. Frenar es 2,5 veces más rápido que acelerar. */
    public static double speed(double now, int throttle, double max, double reverse, double acceleration) {
        double target = throttle > 0 ? max : throttle < 0 ? -reverse : 0;
        boolean braking = throttle != 0 && now != 0 && Math.signum(target) != Math.signum(now);
        double most = (braking ? acceleration * 2.5 : acceleration) / TICKS;
        double next = now + Math.clamp(target - now, -most, most);
        return Math.abs(next) < 1e-3 ? 0 : next;
    }

    /** Grados que gira este tick. Las ruedas piden velocidad; con {@code inPlace} gira también parado. */
    public static double turn(double speed, int steer, double degrees, boolean inPlace) {
        if (steer == 0) return 0;
        double grip = Math.min(1, Math.abs(speed) / (inPlace ? 2 : 2.5));
        return steer * degrees / TICKS * (inPlace ? Math.max(.6, grip) : grip) * (speed < 0 ? -1 : 1);
    }

    /** Grados que gira este tick para mirar hacia {@code to}; marcha atrás no invierte el giro. */
    public static double turnTo(double speed, float yaw, float to, double degrees, boolean inPlace) {
        double most = Math.abs(turn(speed, 1, degrees, inPlace));
        double off = ((to - yaw) % 360 + 540) % 360 - 180;
        return Math.clamp(off * .35, -most, most);
    }
}
