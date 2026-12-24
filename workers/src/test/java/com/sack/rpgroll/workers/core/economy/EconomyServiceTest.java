package com.sack.rpgroll.workers.core.economy;

import com.sack.rpgroll.common.integration.VaultEconomy;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

class EconomyServiceTest {

    @Test
    void aRejectedWithdrawalFailsEvenWithEnoughMoney() {
        var employerId = UUID.randomUUID();
        OfflinePlayer employer = mock(OfflinePlayer.class);
        Economy economy = mock(Economy.class);
        when(economy.has(employer, 50)).thenReturn(true);
        when(economy.withdrawPlayer(employer, 50))
                .thenReturn(new EconomyResponse(0, 100, EconomyResponse.ResponseType.FAILURE, "blocked"));

        try (var vault = mockStatic(VaultEconomy.class); var bukkit = mockStatic(Bukkit.class)) {
            vault.when(VaultEconomy::isAvailable).thenReturn(true);
            vault.when(VaultEconomy::get).thenReturn(Optional.of(economy));
            bukkit.when(() -> Bukkit.getOfflinePlayer(employerId)).thenReturn(employer);

            assertFalse(new EconomyService().charge(employerId, 50));
        }
    }
}
