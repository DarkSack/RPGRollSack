package com.sack.rpgroll.vehicles.def;

import java.util.List;
import java.util.Map;

/**
 * Un vehículo de {@code vehicles/<id>.yml}.
 *
 * @param cooling calor que pierde por segundo sin módulos
 * @param turret  si todo menos el tren de rodaje gira hacia donde trabaja el brazo
 */
public record VehicleDef(String id, int tier, String item, double forward, double reverse, double acceleration, double turn, int driveEnergy,
                         double width, double height, double length, double seat, int tunnelWidth, int tunnelHeight,
                         double drillStart, double drillReach, long battery, int storage, double cooling, boolean turret,
                         Map<SlotType, SlotDef> slots, Map<SlotType, String> defaults, List<Part> body) {
}
