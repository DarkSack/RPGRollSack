package com.sack.rpgroll.dungeons.natural;

/** Lo que muestra {@code /dungeonadmin natural list} de cada ruina natural. */
public enum NaturalStatus {
    /** Registrada en el servidor y sin cambios desde que arrancó: sale en chunks nuevos. */
    ACTIVE,
    /** Sus archivos cambiaron o el servidor aún no la conoce: hace falta reiniciar. */
    PENDING_RESTART,
    /** Apagada (ella o todas) o con un problema que impide escribirla. */
    DISABLED
}
