package com.sack.rpgroll.traders.storage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Diario, buzón y usos. Las escrituras no esperan; las lecturas sí (solo al arrancar y en comandos). */
public interface TradeStore {

    void saveJournal(JournalRow row);

    /** Filas PENDING y TAKEN. */
    List<JournalRow> openJournal();

    Optional<JournalRow> journal(UUID tx);

    /** Las últimas {@code limit} filas del jugador, de la más nueva a la más vieja. */
    List<JournalRow> history(UUID player, int limit);

    void addMail(MailRow row);

    List<MailRow> mail(UUID player);

    void deleteMail(long id);

    void saveUsage(UsageRow row);

    List<UsageRow> allUsage();

    void deleteUsage(String scopeKey, String tradeId);
}
