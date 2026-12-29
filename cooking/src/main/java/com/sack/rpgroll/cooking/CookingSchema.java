package com.sack.rpgroll.cooking;

import com.sack.rpgroll.common.storage.Schema;

import java.util.List;

/** Las tablas del módulo. Un paso por versión: uno que ya salió no se edita, se añade otro. */
public final class CookingSchema {

    public static final List<Schema.Step> STEPS = List.of(d -> List.of(
            "CREATE TABLE IF NOT EXISTS chef(player " + d.shortText() + " PRIMARY KEY, xp BIGINT NOT NULL, specialty "
                    + d.shortText() + ", recent TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS chef_dish(player " + d.shortText() + " NOT NULL, dish " + d.shortText() + " NOT NULL,"
                    + " cooked INTEGER NOT NULL, best INTEGER NOT NULL, PRIMARY KEY(player, dish))",
            "CREATE TABLE IF NOT EXISTS chef_page(player " + d.shortText() + " NOT NULL, recipe " + d.shortText()
                    + " NOT NULL, PRIMARY KEY(player, recipe))"),
            // 0.7.0
            d -> List.of(
            "CREATE TABLE IF NOT EXISTS restaurant(id " + d.shortText() + " PRIMARY KEY, owner " + d.shortText() + " NOT NULL, name "
                    + d.shortText() + " NOT NULL, world " + d.shortText() + " NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL,"
                    + " z INTEGER NOT NULL, serving INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS restaurant_dish(restaurant " + d.shortText() + " NOT NULL, dish " + d.shortText()
                    + " NOT NULL, price DOUBLE NOT NULL, PRIMARY KEY(restaurant, dish))",
            "CREATE TABLE IF NOT EXISTS restaurant_order(id " + d.shortText() + " PRIMARY KEY, restaurant " + d.shortText()
                    + " NOT NULL, customer " + d.shortText() + " NOT NULL, dish " + d.shortText() + " NOT NULL, price DOUBLE NOT NULL,"
                    + " made BIGINT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS contest(id " + d.shortText() + " PRIMARY KEY, dish " + d.shortText() + " NOT NULL, starts BIGINT NOT NULL,"
                    + " ends BIGINT NOT NULL, closed INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS contest_entry(contest " + d.shortText() + " NOT NULL, player " + d.shortText() + " NOT NULL, name "
                    + d.shortText() + " NOT NULL, quality INTEGER NOT NULL, made BIGINT NOT NULL, place INTEGER NOT NULL, rewarded INTEGER NOT NULL,"
                    + " PRIMARY KEY(contest, player))"));

    private CookingSchema() {
    }
}
