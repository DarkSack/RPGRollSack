package com.sack.rpgroll.traders.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.quests.api.QuestCompleteEvent;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class QuestReputationListenerTest {

    @Test
    void aFinishedQuestGivesItsPoints() {
        Shop shop = new Shop();
        shop.reputationSettings = Settings.reputation(
                "sources: {quests: [{quest: 'mineria_*', target: gremio_subterraneo, points: 25}]}");
        Player ana = mock(Player.class);
        UUID id = new UUID(0, 1);
        when(ana.getUniqueId()).thenReturn(id);
        new QuestReputationListener(shop.reputation).onQuest(new QuestCompleteEvent(ana, "mineria_2"));
        assertEquals(25, shop.reputation.points(id, Target.faction("gremio_subterraneo")));
    }

    /** Pagan su propia reputación. */
    @Test
    void contractsDoNotCount() {
        Shop shop = new Shop();
        shop.reputationSettings = Settings.reputation(
                "sources: {quests: [{quest: '*', target: gremio_subterraneo, points: 25}]}");
        Player ana = mock(Player.class);
        UUID id = new UUID(0, 1);
        when(ana.getUniqueId()).thenReturn(id);
        new QuestReputationListener(shop.reputation).onQuest(new QuestCompleteEvent(ana, "traders_saco_v"));
        assertEquals(0, shop.reputation.points(id, Target.faction("gremio_subterraneo")));
    }
}
