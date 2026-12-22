package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.traders.reputation.Target;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class TradersPlaceholdersTest {

    static final UUID ANA = new UUID(0, 1);

    final Shop shop = new Shop();
    final ContractService contracts = mock(ContractService.class);
    final Player ana = mock(Player.class);
    final TradersPlaceholders p = new TradersPlaceholders("0.7.0", shop.reputation, contracts);

    String ask(String params) {
        when(ana.getUniqueId()).thenReturn(ANA);
        return p.onPlaceholderRequest(ana, params);
    }

    @Test
    void pointsAndLevelOfATraderAndOfAFaction() {
        shop.reputation.set(ANA, Target.trader("farmer"), 210.7);
        shop.reputation.set(ANA, Target.faction("gremio_subterraneo"), -30);
        assertEquals("210", ask("rep_farmer"));
        assertEquals("&aConocido", ask("level_farmer"));
        assertEquals("210", ask("REP_Farmer"));
        assertEquals("-30", ask("rep_gremio_subterraneo"));
        assertEquals("0", ask("rep_blacksmith"));
        assertEquals("&7Desconocido", ask("level_blacksmith"));
    }

    @Test
    void activeContracts() {
        when(contracts.activeCount(ANA)).thenReturn(2);
        assertEquals("2", ask("contracts_active"));
    }

    @Test
    void whatDoesNotExistStaysAsWritten() {
        assertNull(ask("rep_noexiste"));
        assertNull(ask("level_"));
        assertNull(ask("otra_cosa"));
    }

    @Test
    void withoutAPlayerItIsEmpty() {
        assertEquals("", p.onPlaceholderRequest(null, "rep_farmer"));
    }

    @Test
    void itIsCalledRpgtraders() {
        assertEquals("rpgtraders", p.getIdentifier());
        assertEquals("0.7.0", p.getVersion());
        assertEquals(true, p.persist());
    }
}
