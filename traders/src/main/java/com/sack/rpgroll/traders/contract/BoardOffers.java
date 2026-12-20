package com.sack.rpgroll.traders.contract;

import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.util.Periods;
import com.sack.rpgroll.traders.util.Seeds;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Qué encargos hay ahora en un tablero. Sale de la hora: no hay nada que guardar. */
public final class BoardOffers {

    /** @param since cuándo empezó el periodo en el que sale */
    public record Offer(ContractDef contract, Instant since, Instant until) {
    }

    private final Periods periods;

    public BoardOffers(Periods periods) {
        this.periods = periods;
    }

    /**
     * Las diarias, las semanales y la especial, sin repetir plantilla.
     *
     * @param rerolls cuántas veces ha vuelto a sortear hoy el jugador; con 0 ve lo mismo que todos
     * @param usable  lo que no pase no entra en el sorteo
     */
    public List<Offer> offers(BoardDef board, ContractSettings settings, UUID player, int rerolls,
                              Predicate<ContractDef> usable) {
        List<Offer> out = new ArrayList<>();
        daily(board, settings, player, rerolls, usable)
                .forEach(c -> out.add(new Offer(c, periods.dayStart(), periods.dayEnd())));
        draw(board, settings, Slot.WEEKLY, board.weekly(),
                new Random(Seeds.of(board.id() + "|" + Slot.WEEKLY + "|" + periods.week())), usable)
                .forEach(c -> out.add(new Offer(c, periods.weekStart(), periods.weekEnd())));
        Random special = new Random(Seeds.of(board.id() + "|" + Slot.SPECIAL + "|" + periods.day()));
        if (special.nextDouble() < board.specialChance()) {
            draw(board, settings, Slot.SPECIAL, 1, special, usable)
                    .forEach(c -> out.add(new Offer(c, periods.dayStart(), periods.dayEnd())));
        }
        return out;
    }

    /** Cada sorteo deja fuera lo que el jugador ya vio hoy: lo paga. Si no queda bastante, completa con lo repetido. */
    private List<ContractDef> daily(BoardDef board, ContractSettings settings, UUID player, int rerolls,
                                    Predicate<ContractDef> usable) {
        String today = board.id() + "|" + Slot.DAILY + "|" + periods.day();
        Set<ContractDef> seen = new HashSet<>();
        List<ContractDef> out = List.of();
        for (int i = 0; i <= rerolls; i++) {
            Random random = new Random(Seeds.of(i > 0 ? today + "|" + player + "|" + i : today));
            List<ContractDef> now = draw(board, settings, Slot.DAILY, board.daily(), random,
                    usable.and(c -> !seen.contains(c)));
            Set<String> templates = now.stream().map(ContractDef::template).collect(Collectors.toSet());
            now.addAll(draw(board, settings, Slot.DAILY, board.daily() - now.size(), random,
                    usable.and(c -> !templates.contains(c.template()))));
            seen.addAll(now);
            out = now;
        }
        return out;
    }

    /** Plantillas distintas, cada una con el peso de su rareza; de cada una, cualquiera de sus variantes. */
    private static List<ContractDef> draw(BoardDef board, ContractSettings settings, Slot slot, int count,
                                          Random random, Predicate<ContractDef> usable) {
        List<List<ContractDef>> pool = new ArrayList<>();
        for (String template : board.templates()) {
            List<ContractDef> variants = settings.contracts().stream()
                    .filter(c -> c.template().equals(template) && c.slot() == slot && settings.weight(c.rarity()) > 0)
                    .filter(usable).toList();
            if (!variants.isEmpty()) {
                pool.add(variants);
            }
        }
        List<ContractDef> out = new ArrayList<>();
        while (out.size() < count && !pool.isEmpty()) {
            long total = pool.stream().mapToLong(v -> settings.weight(v.getFirst().rarity())).sum();
            long at = random.nextLong(total);
            int chosen = 0;
            while ((at -= settings.weight(pool.get(chosen).getFirst().rarity())) >= 0) {
                chosen++;
            }
            List<ContractDef> variants = pool.remove(chosen);
            out.add(variants.get(random.nextInt(variants.size())));
        }
        return out;
    }
}
