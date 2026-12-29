package com.sack.rpgroll.utilities.api;

/** Papel de un dispositivo en una red de energía. */
public enum EnergyRole { PRODUCER, CONSUMER, STORAGE, CABLE,
    /** Gasta lo que sobra cuando ya está todo lleno. */
    SINK }
