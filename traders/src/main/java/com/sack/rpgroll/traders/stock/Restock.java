package com.sack.rpgroll.traders.stock;

import com.sack.rpgroll.traders.model.RestockRule;
import com.sack.rpgroll.traders.util.Seeds;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.OptionalLong;

/** Qué usos siguen contando ahora. Se calcula al preguntar: nada corre de fondo y un reinicio no cambia nada. */
final class Restock {

    private Restock() {
    }

    /** @param next cuándo vuelve algo; vacío si no hay usos o no se repone solo */
    record State(int used, long windowStart, OptionalLong next) {
    }

    /** @param seed distingue unas ventanas al azar de otras */
    static State at(RestockRule rule, int used, long windowStart, long now, ZoneId zone, String seed) {
        // Reloj atrasado: la ventana empieza ahora, ni se repone de golpe ni se espera a la hora de antes.
        long start = Math.min(windowStart, now);
        if (used <= 0) {
            return new State(0, start, OptionalLong.empty());
        }
        if (rule == null) {
            return new State(used, start, OptionalLong.empty());
        }
        int left = used;
        long next = next(rule, start, zone, seed);
        while (next <= now) {
            start = next;
            left = rule.amount() == 0 ? 0 : left - rule.amount();
            if (left <= 0) {
                return new State(0, start, OptionalLong.empty());
            }
            next = next(rule, start, zone, seed);
        }
        return new State(left, start, OptionalLong.of(next));
    }

    private static long next(RestockRule rule, long start, ZoneId zone, String seed) {
        if (rule.every() != null) {
            return start + rule.every().toMillis();
        }
        if (rule.at() != null) {
            ZonedDateTime from = Instant.ofEpochMilli(start).atZone(zone);
            ZonedDateTime today = from.toLocalDate().atTime(rule.at()).atZone(zone);
            return (today.isAfter(from) ? today : from.toLocalDate().plusDays(1).atTime(rule.at()).atZone(zone))
                    .toInstant().toEpochMilli();
        }
        long min = rule.min().toMillis();
        long span = rule.max().toMillis() - min + 1;
        return start + min + Math.floorMod(Seeds.of(seed + "|" + start), span);
    }
}
