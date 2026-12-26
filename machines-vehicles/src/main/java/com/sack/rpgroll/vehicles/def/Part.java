package com.sack.rpgroll.vehicles.def;

/** Una pieza visible: su modelo y su centro, con el frente hacia +z y el suelo en y = 0. */
public record Part(String model, Spin spin, double x, double y, double z) {
    /** Cómo se anima. */
    public enum Spin { NONE, WHEEL, DRILL, TRACK }
}
