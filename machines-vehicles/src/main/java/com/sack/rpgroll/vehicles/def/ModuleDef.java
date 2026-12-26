package com.sack.rpgroll.vehicles.def;

import java.util.List;
import java.util.Map;

/** Un módulo de {@code modules/<id>.yml}. */
public record ModuleDef(String id, SlotType slot, Size size, int tier, List<Part> parts, Map<String, Double> stats) {
    public enum Size { SMALL, MEDIUM, LARGE }

    public double stat(String key, double missing) {
        return stats.getOrDefault(key, missing);
    }
}
