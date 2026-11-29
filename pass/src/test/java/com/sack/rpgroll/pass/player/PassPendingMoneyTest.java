package com.sack.rpgroll.pass.player;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.pass.reward.Reward;
import com.sack.rpgroll.pass.reward.RewardService;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PassPendingMoneyTest {
    @TempDir Path folder;

    @Test
    void grantingWithoutAnEconomyLeavesThePaymentOnDisk() {
        UUID uuid = UUID.randomUUID();
        Logger logger = Logger.getAnonymousLogger();
        PassPlayerStore store = new PassPlayerStore(folder.toFile(), logger);
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(logger);
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
        LangManager lang = mock(LangManager.class);

        new RewardService(plugin, lang, store).grant(player, new Reward(Reward.Type.MONEY, null, 25, "money:25"));

        assertEquals(List.of(25.0), new PassPlayerStore(folder.toFile(), logger).get(uuid).pendingMoney().snapshot());
        verify(lang).send(player, "money_rewards.pending", "amount", 25);
    }

    @Test
    void retriesOnlyRejectedMoneyAcrossSessionsWithoutResettingClaim() {
        UUID uuid = UUID.randomUUID();
        PassPlayerStore first = new PassPlayerStore(folder.toFile(), Logger.getAnonymousLogger());
        PassPlayer player = first.get(uuid);
        player.markClaimed(2, false);
        player.pendingMoney().add(100);
        player.pendingMoney().add(10);
        first.unload(uuid);

        PassPlayerStore next = new PassPlayerStore(folder.toFile(), Logger.getAnonymousLogger());
        PassPlayer reloaded = next.get(uuid);
        assertTrue(reloaded.hasClaimed(2, false));
        assertTrue(reloaded.pendingMoney().retry(amount -> amount <= 10));
        assertTrue(next.save(reloaded));
        assertEquals(List.of(100.0), first.get(uuid).pendingMoney().snapshot());
        assertTrue(first.get(uuid).hasClaimed(2, false));
    }
}
