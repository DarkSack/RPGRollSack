package com.sack.rpgroll.traders.model;

import java.time.Duration;
import java.util.List;

/** De {@code pool} salen {@code show} intercambios, y cambian cada {@code every}. */
public record RotationDef(List<String> pool, int show, Duration every) {

    public RotationDef {
        pool = List.copyOf(pool);
    }
}
