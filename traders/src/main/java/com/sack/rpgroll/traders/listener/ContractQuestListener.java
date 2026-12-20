package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.quests.api.QuestCompleteEvent;
import com.sack.rpgroll.traders.contract.ContractService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Paga el contrato cuya misión se completa. Solo se registra con Quests instalado. */
public final class ContractQuestListener implements Listener {

    private final ContractService contracts;

    public ContractQuestListener(ContractService contracts) {
        this.contracts = contracts;
    }

    @EventHandler
    public void onQuest(QuestCompleteEvent event) {
        contracts.completed(event.getPlayer().getUniqueId(), event.getQuestId());
    }
}
