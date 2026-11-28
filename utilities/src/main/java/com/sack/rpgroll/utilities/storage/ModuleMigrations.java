package com.sack.rpgroll.utilities.storage;

import java.util.List;

/** Migraciones de un módulo (el núcleo o una expansión). Cada módulo lleva su propia versión en {@code u_schema}. */
public interface ModuleMigrations {
    /** Nombre estable del módulo: "core", "machines"... */
    String module();

    /** {@code versions.get(0)} es la v1. Una versión que ya salió no se edita: se añade otra. Cada sentencia debe poder repetirse. */
    List<List<String>> versions(Dialect d);
}
