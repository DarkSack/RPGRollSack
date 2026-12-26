package com.sack.rpgroll.vehicles.def;

import java.util.List;
import java.util.Map;

/** Un vehículo de {@code vehicles/<id>.yml}. */
public record VehicleDef(String id, int tier, double forward, double reverse, double acceleration, double turn, int driveEnergy,
                         double width, double height, double length, double seat, int tunnelWidth, int tunnelHeight,
                         double drillStart, double drillReach, long battery, int storage,
                         Map<SlotType, ModuleDef.Size> slots, Map<SlotType, String> defaults, List<Part> body) {
}
