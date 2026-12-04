package com.sack.rpgroll.dungeons.core;

public enum DungeonRoomType {
    ENTRANCE(5),
    COMBAT(0),
    PUZZLE(0),
    REST(20),
    TREASURE(20),
    BOSS(0),
    EVENT(0),
    STORY(10),
    CINEMATIC(10);

    private final int staySeconds;

    DungeonRoomType(int staySeconds) {
        this.staySeconds = staySeconds;
    }

    /**
     * Cuánto se queda el grupo si la sala no tiene oleadas, jefe ni objetivos. Para otro tiempo, un objetivo
     * {@code SURVIVE_TIME} en la sala.
     */
    public int staySeconds() {
        return staySeconds;
    }
}
