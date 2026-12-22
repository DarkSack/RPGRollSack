package com.sack.rpgroll.traders.storage;

import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.stall.Stall;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Diario, buzón y usos. Las escrituras no esperan. Las lecturas con jugadores dentro devuelven un futuro que se
 * completa fuera del hilo principal; {@link #openJournal} y las que
 * empiezan por {@code all} esperan, y solo se usan al arrancar.
 */
public interface TradeStore {

    /** ¿Responde la base? Si no, pide reconectar en segundo plano y guardar lo que quedó esperando. */
    boolean available();

    void saveJournal(JournalRow row);

    /** Filas PENDING y TAKEN. */
    List<JournalRow> openJournal();

    CompletableFuture<Optional<JournalRow>> journal(UUID tx);

    /** Las últimas {@code limit} filas del jugador, de la más nueva a la más vieja. */
    CompletableFuture<List<JournalRow>> history(UUID player, int limit);

    /** Lo entregado desde {@code since} (milisegundos epoch), sumado por comerciante, intercambio y moneda. */
    CompletableFuture<List<TradeTotal>> totals(long since);

    void addMail(MailRow row);

    CompletableFuture<List<MailRow>> mail(UUID player);

    void deleteMail(long id);

    void saveUsage(UsageRow row);

    List<UsageRow> allUsage();

    void deleteUsage(String scopeKey, String tradeId);

    /** Solo comerciantes permanentes; no cambian después de guardarse. */
    void saveInstance(TraderInstance instance);

    void deleteInstance(UUID id);

    List<TraderInstance> allInstances();

    void saveDemand(DemandRow row);

    List<DemandRow> allDemand();

    void saveReputation(ReputationRow row);

    List<ReputationRow> allReputation();

    /** Una fila por jugador y encargo: la de la última vez que lo aceptó. */
    void saveContract(ContractRow row);

    List<ContractRow> allContracts();

    /** Una fila por jugador y tablero: la del último día que sorteó. */
    void saveReroll(RerollRow row);

    List<RerollRow> allRerolls();

    void saveStall(Stall stall);

    void deleteStall(UUID id);

    List<Stall> allStalls();
}
