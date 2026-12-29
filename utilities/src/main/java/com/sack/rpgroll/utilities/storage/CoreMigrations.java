package com.sack.rpgroll.utilities.storage;

import java.util.List;

/** Tablas del núcleo: dispositivos, su inventario, sus fluidos y sus cantidades, confianza, diario de entregas, auditoría, entidades recogidas y cofres. */
public final class CoreMigrations implements ModuleMigrations {

    @Override
    public String module() {
        return "core";
    }

    @Override
    public List<List<String>> versions(Dialect d) {
        String t = d.shortText();
        // v1 se editó antes de publicarse (como Structures): world/x/y/z admiten NULL, que es un dispositivo «en forma
        // de ítem» (roto, con su contenido en la base); UNIQUE(world,x,y,z) admite varios NULL en SQLite y MySQL. El
        // inventario es MEDIUMBLOB en MySQL por la misma razón (sin publicar, se edita aquí).
        return List.of(List.of(
                "CREATE TABLE IF NOT EXISTS u_device(id " + t + " PRIMARY KEY, type " + t + " NOT NULL, world " + t
                        + ", x INTEGER, y INTEGER, z INTEGER, owner " + t
                        + " NOT NULL, access " + t + " NOT NULL DEFAULT 'TRUSTED', state " + t
                        + " NOT NULL DEFAULT 'PENDING', data TEXT, broken INTEGER NOT NULL DEFAULT 0,"
                        + " created_at BIGINT NOT NULL, updated_at BIGINT NOT NULL, UNIQUE(world, x, y, z))",
                "CREATE TABLE IF NOT EXISTS u_device_inv(device_id " + t + " NOT NULL, slot INTEGER NOT NULL,"
                        + " item " + d.blob() + " NOT NULL, PRIMARY KEY(device_id, slot),"
                        + " FOREIGN KEY(device_id) REFERENCES u_device(id) ON DELETE CASCADE)",
                "CREATE TABLE IF NOT EXISTS u_trust(owner " + t + " NOT NULL, trusted " + t
                        + " NOT NULL, PRIMARY KEY(owner, trusted))",
                "CREATE TABLE IF NOT EXISTS u_journal(id " + d.autoId() + ", kind " + t
                        + " NOT NULL, payload TEXT NOT NULL, status " + t + " NOT NULL DEFAULT 'pending',"
                        + " created_at BIGINT NOT NULL, updated_at BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS u_audit(id " + d.autoId() + ", actor " + t + " NOT NULL, action " + t
                        + " NOT NULL, target " + t + ", detail TEXT, created_at BIGINT NOT NULL)"),
                // v2 (fase 4B-2): los fluidos de cada depósito, junto al inventario y con su misma suerte al borrar
                List.of("CREATE TABLE IF NOT EXISTS u_device_fluid(device_id " + t + " NOT NULL, tank INTEGER NOT NULL,"
                        + " fluid " + t + " NOT NULL, amount BIGINT NOT NULL, PRIMARY KEY(device_id, tank),"
                        + " FOREIGN KEY(device_id) REFERENCES u_device(id) ON DELETE CASCADE)"),
                // v3 (fase 4D-2): lo que un recolector cogió del suelo, por si una caída lo devuelve al mundo
                List.of("CREATE TABLE IF NOT EXISTS u_absorbed(entity " + t + " PRIMARY KEY, absorbed_at BIGINT NOT NULL)"),
                // v4 (fase 5A): lo que las tuberías mueven en los cofres del juego, para ponerlos al día tras una caída
                List.of("CREATE TABLE IF NOT EXISTS u_chest(id " + t + " PRIMARY KEY, world " + t
                                + " NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL, gone_at BIGINT)",
                        "CREATE TABLE IF NOT EXISTS u_chest_move(chest " + t + " NOT NULL, seq BIGINT NOT NULL, item_hash " + t
                                + " NOT NULL, item " + d.blob() + " NOT NULL, amount INTEGER NOT NULL, at BIGINT NOT NULL,"
                                + " PRIMARY KEY(chest, seq, item_hash))"),
                // v5 (fase 5D): los cofres que recuerda cada indexador y lo que tenían al descargarse
                List.of("CREATE TABLE IF NOT EXISTS u_index_chest(world " + t + " NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL,"
                                + " z INTEGER NOT NULL, contents " + d.blob() + " NOT NULL, seen_at BIGINT NOT NULL, PRIMARY KEY(world, x, y, z))",
                        "CREATE TABLE IF NOT EXISTS u_index_link(world " + t + " NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL,"
                                + " z INTEGER NOT NULL, indexer " + t + " NOT NULL, path TEXT NOT NULL, PRIMARY KEY(world, x, y, z, indexer))"),
                // v6 (fase 6A): lo que pasa de una pila, un objeto y su cantidad por compartimento
                List.of("CREATE TABLE IF NOT EXISTS u_device_bin(device_id " + t + " NOT NULL, bin INTEGER NOT NULL,"
                        + " item " + d.blob() + " NOT NULL, amount BIGINT NOT NULL, PRIMARY KEY(device_id, bin),"
                        + " FOREIGN KEY(device_id) REFERENCES u_device(id) ON DELETE CASCADE)"),
                // v7 (fase 6B): los discos, con la llave que los distingue de sus copias, y lo que guardan
                List.of("CREATE TABLE IF NOT EXISTS u_disk(id " + t + " PRIMARY KEY, type " + t + " NOT NULL, lock_key " + t
                                + " NOT NULL, drive " + t + ", holder " + t + ", lost_at BIGINT)",
                        "CREATE INDEX u_disk_drive ON u_disk(drive)",
                        "CREATE INDEX u_disk_holder ON u_disk(holder)",
                        "CREATE TABLE IF NOT EXISTS u_disk_item(disk " + t + " NOT NULL, line INTEGER NOT NULL, item " + d.blob()
                                + " NOT NULL, amount BIGINT NOT NULL, PRIMARY KEY(disk, line),"
                                + " FOREIGN KEY(disk) REFERENCES u_disk(id) ON DELETE CASCADE)"));
    }
}
