package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.storage.ContractRow;
import com.sack.rpgroll.traders.storage.ReputationRow;
import com.sack.rpgroll.traders.storage.RerollRow;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.stall.Stall;
import com.sack.rpgroll.traders.storage.DemandRow;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.storage.MailRow;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.storage.TradeTotal;
import com.sack.rpgroll.traders.storage.UsageRow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** TradeStore en memoria, con el mismo contrato que SqlTradeStore. */
public final class MemoryTradeStore implements TradeStore {

    public final Map<UUID, JournalRow> journal = new LinkedHashMap<>();
    public final Map<Long, MailRow> mail = new LinkedHashMap<>();
    public final Map<String, UsageRow> usage = new LinkedHashMap<>();
    /** Cuándo responden las lecturas; sin completar = base de datos lenta. */
    public CompletableFuture<Void> reads = CompletableFuture.completedFuture(null);
    public final Map<UUID, TraderInstance> instances = new java.util.LinkedHashMap<>();
    public final Map<String, DemandRow> demand = new LinkedHashMap<>();
    public final Map<String, ReputationRow> reputation = new LinkedHashMap<>();
    public final Map<String, ContractRow> contracts = new LinkedHashMap<>();
    public final Map<String, RerollRow> rerolls = new LinkedHashMap<>();
    public final Map<UUID, Stall> stalls = new LinkedHashMap<>();
    public boolean down;
    private long nextMail = 1;

    /** La lectura ve lo que había al pedirla, como la cola de SqlTradeStore. */
    private <T> CompletableFuture<T> read(T value) {
        return reads.thenApply(v -> value);
    }

    @Override
    public boolean available() {
        return !down;
    }

    @Override
    public void saveJournal(JournalRow row) {
        journal.put(row.tx(), row);
    }

    @Override
    public List<JournalRow> openJournal() {
        return journal.values().stream()
                .filter(r -> r.state() == JournalState.PENDING || r.state() == JournalState.TAKEN).toList();
    }

    @Override
    public CompletableFuture<Optional<JournalRow>> journal(UUID tx) {
        return read(Optional.ofNullable(journal.get(tx)));
    }

    @Override
    public CompletableFuture<List<JournalRow>> history(UUID player, int limit) {
        List<JournalRow> rows = new ArrayList<>(journal.values().stream().filter(r -> r.player().equals(player)).toList());
        rows.sort(Comparator.comparingLong(JournalRow::createdAt).reversed());
        return read(rows.subList(0, Math.min(limit, rows.size())));
    }

    @Override
    public CompletableFuture<List<TradeTotal>> totals(long since) {
        Map<List<String>, TradeTotal> sums = new LinkedHashMap<>();
        journal.values().stream().filter(r -> r.createdAt() >= since)
                .filter(r -> r.state() == JournalState.COMMITTED || r.state() == JournalState.MAILED)
                .forEach(r -> sums.merge(Arrays.asList(r.trader(), r.trade(), r.currency()),
                        new TradeTotal(r.trader(), r.trade(), r.currency(), r.times(), Math.max(0, r.money()), Math.max(0, -r.money())),
                        (a, b) -> new TradeTotal(a.trader(), a.trade(), a.currency(), a.deals() + b.deals(),
                                a.charged() + b.charged(), a.paid() + b.paid())));
        return read(List.copyOf(sums.values()));
    }

    @Override
    public void addMail(MailRow row) {
        long id = nextMail++;
        mail.put(id, new MailRow(id, row.player(), row.items(), row.currency(), row.money(), row.reason(),
                row.createdAt()));
    }

    @Override
    public CompletableFuture<List<MailRow>> mail(UUID player) {
        return read(mail.values().stream().filter(m -> m.player().equals(player)).toList());
    }

    @Override
    public void deleteMail(long id) {
        mail.remove(id);
    }

    @Override
    public void saveUsage(UsageRow row) {
        usage.put(row.scopeKey() + "|" + row.tradeId(), row);
    }

    @Override
    public List<UsageRow> allUsage() {
        return List.copyOf(usage.values());
    }

    @Override
    public void deleteUsage(String scopeKey, String tradeId) {
        usage.remove(scopeKey + "|" + tradeId);
    }

    @Override
    public void saveInstance(TraderInstance i) {
        instances.put(i.id(), i);
    }

    @Override
    public void deleteInstance(UUID id) {
        instances.remove(id);
    }

    @Override
    public List<TraderInstance> allInstances() {
        return List.copyOf(instances.values());
    }

    @Override
    public void saveDemand(DemandRow row) {
        demand.put(row.trader() + "|" + row.trade(), row);
    }

    @Override
    public List<DemandRow> allDemand() {
        return List.copyOf(demand.values());
    }

    @Override
    public void saveReputation(ReputationRow row) {
        reputation.put(row.player() + "|" + row.target(), row);
    }

    @Override
    public List<ReputationRow> allReputation() {
        return List.copyOf(reputation.values());
    }

    @Override
    public void saveContract(ContractRow row) {
        contracts.put(row.player() + "|" + row.contract(), row);
    }

    @Override
    public List<ContractRow> allContracts() {
        return List.copyOf(contracts.values());
    }

    @Override
    public void saveReroll(RerollRow row) {
        rerolls.put(row.player() + "|" + row.board(), row);
    }

    @Override
    public List<RerollRow> allRerolls() {
        return List.copyOf(rerolls.values());
    }

    @Override
    public void saveStall(Stall s) {
        stalls.put(s.id(), s);
    }

    @Override
    public void deleteStall(UUID id) {
        stalls.remove(id);
    }

    @Override
    public List<Stall> allStalls() {
        return List.copyOf(stalls.values());
    }
}
