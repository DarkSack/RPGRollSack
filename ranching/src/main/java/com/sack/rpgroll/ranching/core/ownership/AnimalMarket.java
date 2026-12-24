package com.sack.rpgroll.ranching.core.ownership;

import com.sack.rpgroll.common.integration.VaultEconomy;

import com.sack.rpgroll.ranching.core.animal.Animal;
import com.sack.rpgroll.ranching.core.animal.AnimalManager;
import com.sack.rpgroll.ranching.core.breeds.Breed;
import com.sack.rpgroll.ranching.core.breeds.BreedManager;
import com.sack.rpgroll.ranching.core.genetics.GeneManager;
import com.sack.rpgroll.ranching.core.genetics.GeneticsEngine;
import com.sack.rpgroll.ranching.core.species.Sex;
import com.sack.rpgroll.ranching.core.species.Species;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import net.milkbowl.vault.economy.Economy;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/**
 * Comprar y vender animales, con el dinero de Vault: entre jugadores (el dueño pone precio y
 * cualquiera lo compra) y con el servidor (fundadores nuevos de {@code market.server-shop}, y la venta
 * de un animal propio por {@code market.sell-to-server} × su calidad).
 */
public class AnimalMarket {

    public enum Result {
        OK, NO_ECONOMY, DISABLED, NOT_FOR_SALE, OWN_ANIMAL, NOT_OWNER, NO_MONEY, LIMIT, BAD_PRICE, NOT_SELLABLE,
        NO_SPECIES, OFFER_CHANGED, PAYOUT_FAILED, SAVE_FAILED, COMPENSATION_FAILED
    }

    private final AnimalManager animalManager;
    private final SpeciesManager speciesManager;
    private final BreedManager breedManager;
    private final GeneManager geneManager;
    private final GeneticsEngine geneticsEngine;
    private final Random random = new Random();
    private OwnershipSettings settings;

    public AnimalMarket(AnimalManager animalManager, SpeciesManager speciesManager, BreedManager breedManager,
            GeneManager geneManager, GeneticsEngine geneticsEngine, OwnershipSettings settings) {
        this.animalManager = animalManager;
        this.speciesManager = speciesManager;
        this.breedManager = breedManager;
        this.geneManager = geneManager;
        this.geneticsEngine = geneticsEngine;
        this.settings = settings;
    }

    public void configure(OwnershipSettings settings) {
        this.settings = settings;
    }

    public OwnershipSettings settings() {
        return settings;
    }

    /** Si el jugador ya tiene tantos animales como permite {@code ownership.max-animals-per-player}. */
    public boolean atLimit(UUID playerId) {
        return settings.maxAnimalsPerPlayer() > 0 && animalManager.ownedBy(playerId).size() >= settings.maxAnimalsPerPlayer();
    }

    /** Pone en venta (o quita de la venta con precio 0) un animal propio. */
    public Result list(Player owner, Animal animal, double price) {

        if (!settings.marketEnabled()) {
            return Result.DISABLED;
        }
        if (animalManager.get(animal.id()).orElse(null) != animal || !animal.isOwnedBy(owner.getUniqueId())) {
            return Result.NOT_OWNER;
        }
        if (price != 0 && (price < settings.minPrice() || price > settings.maxPrice() || !Double.isFinite(price))) {
            return Result.BAD_PRICE;
        }

        double previousPrice = animal.salePrice();
        animal.setSalePrice(price);
        if (!animalManager.save(animal)) {
            animal.setSalePrice(previousPrice);
            return Result.SAVE_FAILED;
        }
        return Result.OK;
    }

    public Result buy(Player buyer, UUID animalId, UUID sellerId, double price) {

        if (!settings.marketEnabled()) {
            return Result.DISABLED;
        }
        Animal animal = animalManager.get(animalId).orElse(null);
        if (animal == null || !animal.isForSale() || animal.ownerId() == null || !Double.isFinite(animal.salePrice())) {
            return Result.NOT_FOR_SALE;
        }
        if (!animal.ownerId().equals(sellerId) || Double.compare(animal.salePrice(), price) != 0) {
            return Result.OFFER_CHANGED;
        }
        if (animal.isOwnedBy(buyer.getUniqueId())) {
            return Result.OWN_ANIMAL;
        }
        if (atLimit(buyer.getUniqueId())) {
            return Result.LIMIT;
        }

        var economy = VaultEconomy.get().orElse(null);

        if (economy == null) {
            return Result.NO_ECONOMY;
        }

        if (!economy.has(buyer, price) || !economy.withdrawPlayer(buyer, price).transactionSuccess()) {
            return Result.NO_MONEY;
        }

        double sellerPayment = price * (1 - settings.taxPercent() / 100.0);
        OfflinePlayer seller = Bukkit.getOfflinePlayer(sellerId);
        if (sellerPayment > 0 && !economy.depositPlayer(seller, sellerPayment).transactionSuccess()) {
            return refundBuyer(economy, buyer, animal, price) ? Result.PAYOUT_FAILED : Result.COMPENSATION_FAILED;
        }

        animal.setOwnerId(buyer.getUniqueId());
        animal.setSalePrice(0);
        if (!animalManager.save(animal)) {
            animal.setOwnerId(sellerId);
            animal.setSalePrice(price);
            boolean refunded = refundBuyer(economy, buyer, animal, price);
            if (sellerPayment > 0 && !economy.withdrawPlayer(seller, sellerPayment).transactionSuccess()) {
                Bukkit.getLogger().severe("[RPGRoll-Ranching] No se pudo revertir el pago de " + sellerPayment
                        + " a " + sellerId + " por el animal " + animalId);
                return Result.COMPENSATION_FAILED;
            }
            return refunded ? Result.SAVE_FAILED : Result.COMPENSATION_FAILED;
        }
        return Result.OK;
    }

    private boolean refundBuyer(Economy economy, Player buyer, Animal animal, double price) {
        if (economy.depositPlayer(buyer, price).transactionSuccess()) {
            return true;
        }
        Bukkit.getLogger().severe("[RPGRoll-Ranching] No se pudo reintegrar " + price + " a " + buyer.getUniqueId()
                + " por el animal " + animal.id());
        return false;
    }

    /** Lo que pagaría el servidor por este animal; 0 si no lo compra. */
    public double serverPrice(Animal animal) {
        double base = settings.sellToServer().getOrDefault(animal.speciesId().toLowerCase(Locale.ROOT), 0.0);
        return Math.round(base * animal.quality().priceMultiplier() * 100) / 100.0;
    }

    /** Vende un animal propio al servidor: se cobra y el animal desaparece. */
    public Result sellToServer(Player owner, UUID animalId, double price) {

        if (!settings.marketEnabled()) {
            return Result.DISABLED;
        }
        Animal animal = animalManager.get(animalId).orElse(null);
        if (animal == null) {
            return Result.NOT_SELLABLE;
        }
        if (!animal.isOwnedBy(owner.getUniqueId())) {
            return Result.NOT_OWNER;
        }

        double currentPrice = serverPrice(animal);
        if (currentPrice <= 0) {
            return Result.NOT_SELLABLE;
        }
        if (Double.compare(currentPrice, price) != 0) {
            return Result.OFFER_CHANGED;
        }

        var economy = VaultEconomy.get().orElse(null);

        if (economy == null) {
            return Result.NO_ECONOMY;
        }

        if (!economy.depositPlayer(owner, price).transactionSuccess()) {
            return Result.NO_ECONOMY;
        }

        Entity entity = animalManager.entityOf(animal).orElse(null);
        if (!animalManager.tryRemove(animal.id())) {
            if (economy.withdrawPlayer(owner, price).transactionSuccess()) {
                return Result.SAVE_FAILED;
            }
            Bukkit.getLogger().severe("[RPGRoll-Ranching] No se pudo revertir el abono de " + price + " a "
                    + owner.getUniqueId() + " por el animal " + animal.id());
            return Result.COMPENSATION_FAILED;
        }

        if (entity instanceof LivingEntity living) {
            com.sack.rpgroll.common.reskin.EntityReskinService.remove(living);
            com.sack.rpgroll.ranching.integration.ModelsIntegration.remove(living);
        }
        if (entity != null) {
            entity.remove();
        }

        return Result.OK;
    }

    /** Compra al servidor uno de {@code market.server-shop}: un fundador nuevo, suyo, a sus pies. */
    public Result buyFromServer(Player buyer, OwnershipSettings.ServerOffer offer) {

        if (!settings.marketEnabled()) {
            return Result.DISABLED;
        }
        if (!settings.serverShop().contains(offer)) {
            return Result.OFFER_CHANGED;
        }
        if (atLimit(buyer.getUniqueId())) {
            return Result.LIMIT;
        }

        Species species = speciesManager.get(offer.speciesId()).orElse(null);

        if (species == null) {
            return Result.NO_SPECIES;
        }

        var economy = VaultEconomy.get().orElse(null);

        if (economy == null) {
            return Result.NO_ECONOMY;
        }

        if (!economy.has(buyer, offer.price()) || !economy.withdrawPlayer(buyer, offer.price()).transactionSuccess()) {
            return Result.NO_MONEY;
        }

        Breed breed = offer.breedId() == null ? null : breedManager.get(offer.breedId()).orElse(null);
        Sex sex = offer.sex() == null ? (random.nextBoolean() ? Sex.MALE : Sex.FEMALE) : parseSex(offer.sex());
        Location location = buyer.getLocation();
        LivingEntity entity = (LivingEntity) location.getWorld().spawnEntity(location,
                animalManager.resolveEntityType(species));

        animalManager.registerFounder(entity, species, breed, sex, geneticsEngine,
                geneManager.getForSpecies(species.id()), buyer.getUniqueId());
        return Result.OK;
    }

    private Sex parseSex(String raw) {
        try {
            return Sex.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return random.nextBoolean() ? Sex.MALE : Sex.FEMALE;
        }
    }

    /** Un precio escrito a mano. «1,500» no se acepta: se leía 1.5 y el animal salía casi regalado. */
    public static double parsePrice(String text) {
        String price = text.trim().replace(',', '.');
        if (price.matches(".*\\.\\d{3,}")) {
            throw new NumberFormatException(text);
        }
        return Double.parseDouble(price);
    }

    /** El dinero con el formato de la economía de Vault (o el número a secas si no hay). */
    public static String format(double amount) {
        // Sin Vault no existe Economy, y la lambda de abajo no se puede ni crear.
        if (!VaultEconomy.isAvailable()) {
            return String.format(Locale.ROOT, "%.2f", amount);
        }
        return VaultEconomy.get().map(economy -> economy.format(amount)).orElseThrow();
    }

}
