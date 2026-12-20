package com.sack.rpgroll.traders.model;

import java.util.UUID;

/** Con qué comerciante se trata. {@code instance}: cuál de los puestos en el mundo; null = abierto por comando o NPC. */
public record TraderVisit(TraderDef trader, UUID instance) {
}
