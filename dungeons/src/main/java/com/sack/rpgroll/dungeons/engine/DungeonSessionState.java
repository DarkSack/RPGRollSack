package com.sack.rpgroll.dungeons.engine;

public enum DungeonSessionState {
    RUNNING,
    COMPLETED,
    FAILED,
    ABANDONED,
    /** Instanciada guardada para retomarla: sin nadie dentro o con el servidor apagándose. */
    SUSPENDED
}
