package com.sack.rpgroll.vehicles.def;

import java.util.List;
import java.util.Set;

/**
 * Una ranura de un vehículo: dónde se ve lo que lleve y qué admite.
 *
 * @param yaw     hacia dónde mira, en grados: 180 = hacia atrás
 * @param axles   dónde va cada eje, a lo largo; solo para las piezas {@code spin: wheel}
 * @param accepts las clases de módulo que admite; vacío = todas
 */
public record SlotDef(ModuleDef.Size size, double x, double y, double z, double scale, double yaw, List<Double> axles, Set<String> accepts) {
}
