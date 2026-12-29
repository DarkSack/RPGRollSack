package com.sack.rpgroll.common.storage;

import java.sql.Connection;
import java.sql.SQLException;

/** Un trabajo con la conexión, en el hilo de la base. */
@FunctionalInterface
public interface SqlWork<T> {
    T run(Connection connection) throws SQLException;
}
