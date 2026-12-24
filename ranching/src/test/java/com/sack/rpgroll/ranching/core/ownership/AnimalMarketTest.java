package com.sack.rpgroll.ranching.core.ownership;

import com.sack.rpgroll.common.integration.VaultEconomy;
import com.sack.rpgroll.ranching.core.animal.Animal;
import com.sack.rpgroll.ranching.core.animal.AnimalManager;
import com.sack.rpgroll.ranching.core.animal.AnimalStore;
import com.sack.rpgroll.ranching.core.species.Sex;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static com.sack.rpgroll.ranching.core.ownership.AnimalMarket.Result.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AnimalMarketTest {

    private static final double PRICE = 50;
    private static final double SELLER_PAYMENT = 45;
    private static final EconomyResponse SUCCESS = new EconomyResponse(0, 0, EconomyResponse.ResponseType.SUCCESS, null);
    private static final EconomyResponse FAILURE = new EconomyResponse(0, 0, EconomyResponse.ResponseType.FAILURE, "blocked");

    @Test
    void aThousandsSeparatorIsNotADecimalPoint() {
        assertEquals(1500, AnimalMarket.parsePrice(" 1500 "));
        assertEquals(1.5, AnimalMarket.parsePrice("1,5"));
        assertEquals(12.75, AnimalMarket.parsePrice("12.75"));
        for (String price : List.of("1,500", "1.500", "1,500.00", "mucho", "")) {
            assertThrows(NumberFormatException.class, () -> AnimalMarket.parsePrice(price), price);
        }
    }

    @TempDir
    File dataFolder;

    private final UUID sellerId = UUID.randomUUID();
    private final UUID buyerId = UUID.randomUUID();
    private final Player buyer = mock(Player.class);
    private final OfflinePlayer seller = mock(OfflinePlayer.class);
    private final Economy economy = mock(Economy.class);
    private AnimalStore store;
    private AnimalManager manager;
    private AnimalMarket market;
    private Animal animal;

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("test"));
        when(buyer.getUniqueId()).thenReturn(buyerId);
        store = new AnimalStore(plugin);
        var seed = new Animal(UUID.randomUUID(), "cow", null, Sex.FEMALE, Map.of(), Map.of(), List.of(), null, null,
                List.of(), 0, 100, 1000);
        seed.setOwnerId(sellerId);
        seed.setSalePrice(PRICE);
        store.save(seed);
        manager = spy(new AnimalManager(plugin));
        manager.loadAll();
        animal = manager.get(seed.id()).orElseThrow();
        market = new AnimalMarket(manager, null, null, null, null, settings(40, 30));
    }

    @Test
    void failedSellerPaymentRefundsTheBuyerAndTheNextAttemptTransfersOnce() {
        try (var vault = mockStatic(VaultEconomy.class); var bukkit = mockStatic(Bukkit.class)) {
            vault.when(VaultEconomy::get).thenReturn(Optional.of(economy));
            bukkit.when(() -> Bukkit.getOfflinePlayer(sellerId)).thenReturn(seller);
            when(economy.has(buyer, PRICE)).thenReturn(true);
            when(economy.withdrawPlayer(buyer, PRICE)).thenReturn(SUCCESS);
            when(economy.depositPlayer(seller, SELLER_PAYMENT)).thenReturn(FAILURE, SUCCESS);
            when(economy.depositPlayer(buyer, PRICE)).thenReturn(SUCCESS);

            assertEquals(PAYOUT_FAILED, market.buy(buyer, animal.id(), sellerId, PRICE));
            assertEquals(sellerId, animal.ownerId());
            assertEquals(PRICE, animal.salePrice());
            assertEquals(sellerId, store.loadAll().getFirst().ownerId());
            verify(manager, never()).save(animal);

            assertEquals(OK, market.buy(buyer, animal.id(), sellerId, PRICE));
            assertEquals(buyerId, store.loadAll().getFirst().ownerId());
            assertEquals(NOT_FOR_SALE, market.buy(buyer, animal.id(), sellerId, PRICE));

            var transactions = inOrder(economy);
            transactions.verify(economy).withdrawPlayer(buyer, PRICE);
            transactions.verify(economy).depositPlayer(seller, SELLER_PAYMENT);
            transactions.verify(economy).depositPlayer(buyer, PRICE);
            transactions.verify(economy).withdrawPlayer(buyer, PRICE);
            transactions.verify(economy).depositPlayer(seller, SELLER_PAYMENT);
            verify(economy, times(2)).withdrawPlayer(buyer, PRICE);
            verify(economy).depositPlayer(buyer, PRICE);
        }
    }

    @Test
    void failedSaveRestoresTheListingAndReversesBothPayments() {
        try (var vault = mockStatic(VaultEconomy.class); var bukkit = mockStatic(Bukkit.class)) {
            vault.when(VaultEconomy::get).thenReturn(Optional.of(economy));
            bukkit.when(() -> Bukkit.getOfflinePlayer(sellerId)).thenReturn(seller);
            doReturn(false).when(manager).save(animal);
            when(economy.has(buyer, PRICE)).thenReturn(true);
            when(economy.withdrawPlayer(buyer, PRICE)).thenReturn(SUCCESS);
            when(economy.depositPlayer(seller, SELLER_PAYMENT)).thenReturn(SUCCESS);
            when(economy.depositPlayer(buyer, PRICE)).thenReturn(SUCCESS);
            when(economy.withdrawPlayer(seller, SELLER_PAYMENT)).thenReturn(SUCCESS);

            assertEquals(SAVE_FAILED, market.buy(buyer, animal.id(), sellerId, PRICE));
            assertEquals(sellerId, animal.ownerId());
            assertEquals(PRICE, animal.salePrice());
            verify(economy).depositPlayer(buyer, PRICE);
            verify(economy).withdrawPlayer(seller, SELLER_PAYMENT);
        }
    }

    @Test
    void serverSaleReversesPaymentIfDeletionFails() {
        Player owner = mock(Player.class);
        when(owner.getUniqueId()).thenReturn(sellerId);
        double price = market.serverPrice(animal);

        try (var vault = mockStatic(VaultEconomy.class)) {
            vault.when(VaultEconomy::get).thenReturn(Optional.of(economy));
            doReturn(Optional.empty()).when(manager).entityOf(animal);
            doReturn(false).when(manager).tryRemove(animal.id());
            when(economy.depositPlayer(owner, price)).thenReturn(SUCCESS);
            when(economy.withdrawPlayer(owner, price)).thenReturn(SUCCESS);

            assertEquals(SAVE_FAILED, market.sellToServer(owner, animal.id(), price));
            assertEquals(animal, manager.get(animal.id()).orElseThrow());
            assertEquals(sellerId, store.loadAll().getFirst().ownerId());
            verify(economy).withdrawPlayer(owner, price);
        }
    }

    @Test
    void removedAnimalCannotBeBoughtOrSoldFromAnOpenConfirmation() {
        try (var vault = mockStatic(VaultEconomy.class)) {
            manager.remove(animal.id());

            assertEquals(NOT_FOR_SALE, market.buy(buyer, animal.id(), sellerId, PRICE));
            assertEquals(NOT_SELLABLE, market.sellToServer(buyer, animal.id(), 40));
            assertTrue(store.loadAll().isEmpty());
            vault.verifyNoInteractions();
        }
    }

    @Test
    void changedSellerAndPricesRequireANewConfirmation() {
        try (var vault = mockStatic(VaultEconomy.class)) {
            animal.setSalePrice(PRICE + 1);
            assertEquals(OFFER_CHANGED, market.buy(buyer, animal.id(), sellerId, PRICE));

            animal.setOwnerId(buyerId);
            animal.setSalePrice(PRICE);
            assertEquals(OFFER_CHANGED, market.buy(buyer, animal.id(), sellerId, PRICE));

            var oldOffer = market.settings().serverShop().getFirst();
            double oldPrice = market.serverPrice(animal);
            market.configure(settings(45, 35));
            assertEquals(OFFER_CHANGED, market.buyFromServer(buyer, oldOffer));
            assertEquals(OFFER_CHANGED, market.sellToServer(buyer, animal.id(), oldPrice));
            vault.verifyNoInteractions();
        }
    }

    private static OwnershipSettings settings(double serverSell, double serverBuy) {
        return new OwnershipSettings(true, true, 0, 0, true, true, true, 1, 100, 10,
                List.of(new OwnershipSettings.ServerOffer("cow", null, null, serverBuy)), Map.of("cow", serverSell));
    }
}
