package com.sack.rpgroll.traders.model;

public record ItemStackDef(ItemRef ref, int amount) {

    public ItemStackDef {
        if (amount < 1) {
            throw new IllegalArgumentException("amount debe ser 1 o más: " + amount);
        }
    }
}
