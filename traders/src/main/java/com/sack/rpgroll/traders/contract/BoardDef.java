package com.sack.rpgroll.traders.contract;

import java.util.List;

/** @param specialChance de 0 a 1, cada día */
public record BoardDef(String id, String name, int daily, int weekly, double specialChance, List<String> templates) {
}
