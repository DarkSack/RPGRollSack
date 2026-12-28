package com.sack.rpgroll.vehicles.store;

import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.ModuleMigrations;

import java.util.List;

/** Las tablas de los vehículos, dentro de la base de Utilities. */
public final class VehicleMigrations implements ModuleMigrations {
    @Override public String module() { return "vehicles"; }

    @Override public List<List<String>> versions(Dialect d) {
        String id = d.shortText();
        return List.of(List.of(
                // world NULL = en forma de ítem. Una fila entera por vehículo: nunca queda a medias.
                "CREATE TABLE IF NOT EXISTS mv_vehicle(id " + id + " PRIMARY KEY, type " + id + " NOT NULL, owner " + id + " NOT NULL, world " + id
                        + ", x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL, yaw DOUBLE NOT NULL, energy BIGINT NOT NULL, modules TEXT NOT NULL,"
                        + " options INT NOT NULL, cargo " + d.blob() + ", last_used BIGINT NOT NULL)",
                // Los bloques picados hace poco. material vacío = no es una rotura, es un mineral devuelto a su bodega.
                "CREATE TABLE IF NOT EXISTS mv_dug(seq BIGINT PRIMARY KEY, world " + id + " NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, material "
                        + id + " NOT NULL)",
                // Lo que pasó entre el último guardado y una caída: (from_seq, to_seq]
                "CREATE TABLE IF NOT EXISTS mv_lost(from_seq BIGINT PRIMARY KEY, to_seq BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS mv_saved(id INT PRIMARY KEY, seq BIGINT NOT NULL)"), List.of(
                "ALTER TABLE mv_vehicle ADD COLUMN fluid " + id,
                "ALTER TABLE mv_vehicle ADD COLUMN fluid_mb BIGINT NOT NULL DEFAULT 0",
                // Los cofres posados hace poco, con lo de dentro: vuelven si el mundo no llegó a guardarlos.
                "CREATE TABLE IF NOT EXISTS mv_put(seq BIGINT PRIMARY KEY, world " + id + " NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, item "
                        + d.blob() + " NOT NULL)"), List.of(
                "ALTER TABLE mv_vehicle ADD COLUMN made " + id,
                "ALTER TABLE mv_vehicle ADD COLUMN made_mb BIGINT NOT NULL DEFAULT 0"), List.of(
                // De qué cofre toma y en cuál deja quien atiende la planta
                "ALTER TABLE mv_vehicle ADD COLUMN chests " + id), List.of(
                // La zona que cava un minero y por dónde va
                "ALTER TABLE mv_vehicle ADD COLUMN mine TEXT"));
    }
}
