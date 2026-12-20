package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractQuests;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/** RPGRoll-Quests en memoria, con lo que Traders le pide. */
public final class FakeQuests implements ContractQuests {

    public final Map<String, Integer> progress = new LinkedHashMap<>(); // "jugador|misión"
    public final Map<String, Long> completed = new HashMap<>();
    public final List<String> calls = new ArrayList<>();
    public List<String> published = List.of();
    public final Set<String> there = new HashSet<>();

    public static String key(UUID player, String quest) {
        return player + "|" + quest;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public void publish(Collection<ContractDef> contracts) {
        published = contracts.stream().map(ContractDef::id).toList();
    }

    @Override
    public void start(UUID player, ContractDef contract) {
        calls.add("start " + contract.questId());
        progress.put(key(player, contract.questId()), 0);
    }

    @Override
    public void drop(UUID player, String questId) {
        calls.add("drop " + questId);
        progress.remove(key(player, questId));
    }

    @Override
    public OptionalInt progress(UUID player, String questId) {
        Integer n = progress.get(key(player, questId));
        return n == null ? OptionalInt.empty() : OptionalInt.of(n);
    }

    @Override
    public OptionalLong completedAt(UUID player, String questId) {
        Long at = completed.get(key(player, questId));
        return at == null ? OptionalLong.empty() : OptionalLong.of(at);
    }

    @Override
    public Set<String> active(UUID player) {
        Set<String> out = new HashSet<>();
        progress.keySet().stream().filter(k -> k.startsWith(player + "|"))
                .forEach(k -> out.add(k.substring(k.indexOf('|') + 1)));
        return out;
    }

    @Override
    public boolean alreadyThere(UUID player, ContractDef contract) {
        return there.contains(contract.id());
    }
}
