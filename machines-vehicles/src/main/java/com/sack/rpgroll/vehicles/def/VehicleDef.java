package com.sack.rpgroll.vehicles.def;

import com.sack.rpgroll.vehicles.vehicle.ArmMode;

import java.util.List;
import java.util.Map;

/**
 * Un vehículo de {@code vehicles/<id>.yml}.
 *
 * @param cooling calor que pierde por segundo sin módulos
 * @param turret  si todo menos el tren de rodaje gira hacia donde trabaja el brazo
 * @param arm     cómo se maneja su brazo hasta que el piloto elija otra forma
 * @param seatX  lo que el asiento queda a la izquierda del centro; {@code seatZ}, por delante
 * @param seats   los de los acompañantes
 * @param rails   solo anda sobre vías
 * @param fixed   no anda: es un puesto de mando
 * @param offroad lo que corre fuera de la carretera, y {@code forward} en ella; 0 = no es un coche
 * @param horn    el tono de su bocina; 0 = no lleva
 * @param paint   el color con el que sale, 0xRRGGBB, si se puede pintar; -1 = no
 * @param legs    si es un pórtico, el grueso de sus cuatro patas; 0 = es macizo
 */
public record VehicleDef(String id, int tier, String item, double forward, double reverse, double acceleration, double turn, int driveEnergy,
                         double width, double height, double length, double seat, double seatX, double seatZ, List<Seat> seats, int tunnelWidth, int tunnelHeight,
                         double drillStart, double drillReach, long battery, int storage, double cooling, boolean turret, ArmMode arm, boolean rails, boolean fixed, double legs, double offroad, double horn, int paint,
                         Map<SlotType, SlotDef> slots, Map<SlotType, String> defaults, List<Part> body) {
    /** Un asiento, en bloques desde el centro: a la izquierda, sobre el suelo y por delante. */
    public record Seat(double x, double y, double z) {}
}
