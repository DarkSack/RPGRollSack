package com.sack.rpgroll.dungeons.instance;

/** En qué está una parcela del mundo de instancias. */
public enum PlotState {
    /** Libre: se puede volver a pegar. */
    FREE,
    /** Se está pegando la plantilla. */
    BUILDING,
    /** Un grupo juega en ella. */
    IN_USE,
    /** Guardada para una corrida suspendida que puede retomarse. */
    RESERVED
}
