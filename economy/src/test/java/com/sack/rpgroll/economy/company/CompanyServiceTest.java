package com.sack.rpgroll.economy.company;

import com.sack.rpgroll.economy.bank.*;
import com.sack.rpgroll.economy.ledger.TransactionLedger;
import com.sack.rpgroll.economy.wallet.*;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CompanyServiceTest {
    @Test
    void treasuryThatCannotBePaidIsPreservedAndRetriedWithoutDoublePayment() {
        BankManager banks = mock(BankManager.class);
        WalletService wallet = mock(WalletService.class);
        CompanyManager companies = mock(CompanyManager.class);
        CompanyService service = new CompanyService(companies, banks, wallet, mock(TransactionLedger.class));
        UUID owner = UUID.randomUUID();
        BankAccount treasury = new BankAccount(UUID.randomUUID(), BankAccountType.COMPANY, owner, "Treasury");
        treasury.setBalance("gold", 100);
        Company company = new Company(UUID.randomUUID(), "Company", owner, treasury.id());
        when(banks.get(treasury.id())).thenReturn(Optional.of(treasury));
        when(wallet.deposit(eq(owner), eq("gold"), eq(100.0), any(), anyString()))
                .thenReturn(EconomyResult.LIMIT_EXCEEDED, EconomyResult.SUCCESS);
        assertEquals(EconomyResult.LIMIT_EXCEEDED, service.disband(company));
        assertEquals(100, treasury.balance("gold"));
        verify(banks, never()).delete(any());
        verify(companies, never()).delete(any());
        assertEquals(EconomyResult.SUCCESS, service.disband(company));
        assertEquals(0, treasury.balance("gold"));
        verify(banks).save(treasury);
        verify(banks).delete(treasury.id());
        verify(companies).delete(company.id());
    }

    /** Un empleado se ponía el sueldo que quería desde el menú y vaciaba la tesorería al pagar. */
    @Test
    void onlyManagersHireAndFireAndNobodyTouchesTheOwner() {
        CompanyService service = new CompanyService(mock(CompanyManager.class), mock(BankManager.class),
                mock(WalletService.class), mock(TransactionLedger.class));
        UUID owner = UUID.randomUUID();
        UUID manager = UUID.randomUUID();
        UUID employee = UUID.randomUUID();
        Company company = new Company(UUID.randomUUID(), "Company", owner, UUID.randomUUID());
        company.members().put(manager, CompanyRole.MANAGER);

        assertTrue(service.hire(owner, company, employee, 10));
        assertFalse(service.hire(employee, company, employee, 1_000_000));
        assertFalse(service.fire(employee, company, manager));
        assertEquals(10, company.wages().get(employee));

        assertFalse(service.hire(manager, company, owner, 5));
        assertFalse(service.fire(manager, company, owner));
        assertEquals(CompanyRole.OWNER, company.members().get(owner));

        assertTrue(service.hire(owner, company, manager, 50));
        assertEquals(CompanyRole.MANAGER, company.members().get(manager));
        assertTrue(service.fire(manager, company, employee));
        assertFalse(company.isMember(employee));
    }
}
