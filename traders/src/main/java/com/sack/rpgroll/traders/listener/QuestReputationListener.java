package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.quests.api.QuestCompleteEvent;
import com.sack.rpgroll.traders.reputation.ReputationService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Las misiones de RPGRoll-Quests que dan reputación. Solo se registra con Quests instalado. */
public final class QuestReputationListener implements Listener {

    private final ReputationService reputation;

    public QuestReputationListener(ReputationService reputation) {
        this.reputation = reputation;
    }

    @EventHandler
    public void onQuest(QuestCompleteEvent event) {
        reputation.quest(event.getPlayer().getUniqueId(), event.getQuestId());
    }
}
