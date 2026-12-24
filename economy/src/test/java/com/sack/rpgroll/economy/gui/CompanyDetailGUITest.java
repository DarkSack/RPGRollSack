package com.sack.rpgroll.economy.gui;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.economy.bank.BankManager;
import com.sack.rpgroll.economy.company.Company;
import com.sack.rpgroll.economy.company.CompanyManager;
import com.sack.rpgroll.economy.company.CompanyRole;
import com.sack.rpgroll.economy.company.CompanyService;
import com.sack.rpgroll.economy.currency.Currency;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;

/** Los botones de la plantilla son solo de quien administra la empresa. */
class CompanyDetailGUITest {

    @Test
    void anEmployeeCannotHireFireOrPay() {
        LangManager lang = mock(LangManager.class);
        when(lang.component(any(), any(Object[].class))).thenReturn(Component.text("Título"));
        ChatPromptManager prompts = mock(ChatPromptManager.class);
        when(prompts.lang()).thenReturn(lang);
        CurrencyManager currencies = mock(CurrencyManager.class);
        when(currencies.defaultCurrency()).thenReturn(
                new Currency("gold", "Oro", "g", 2, null, null, 0, 0, null, 1, true));
        Player player = mock(Player.class);
        UUID employee = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(employee);
        Company company = new Company(UUID.randomUUID(), "Company", UUID.randomUUID(), UUID.randomUUID());
        company.members().put(employee, CompanyRole.EMPLOYEE);
        CompanyService service = mock(CompanyService.class);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            CompanyDetailGUI menu = new CompanyDetailGUI(player, company, mock(CompanyManager.class), service,
                    mock(BankManager.class), currencies, prompts, () -> { });
            for (int slot : new int[] { CompanyDetailGUI.HIRE_SLOT, CompanyDetailGUI.FIRE_SLOT,
                    CompanyDetailGUI.PAY_SALARIES_SLOT }) {
                InventoryClickEvent click = mock(InventoryClickEvent.class);
                when(click.getSlot()).thenReturn(slot);
                menu.handleClick(click);
            }
        }

        verifyNoInteractions(service);
        verify(prompts, never()).prompt(any(), anyString(), any());
        verify(lang, times(3)).send(eq(player), eq("common.no_permission"));
    }
}
