package com.sack.rpgroll.traders.stall;

import com.sack.rpgroll.economy.api.EconomyAPI;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.shop.PlayerShop;
import com.sack.rpgroll.economy.shop.ShopListing;
import com.sack.rpgroll.economy.shop.ShopManager;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** {@link Shops} sobre RPGRoll-Economy. Solo se carga si el plugin está activo. */
public final class EconomyShops implements Shops {

    /** Va encima de la cabeza del comerciante, a la vista de todos. */
    private static final int MAX_NAME = 40;
    private static final LegacyComponentSerializer COLOURS = LegacyComponentSerializer.builder().character('&').hexColors()
            .build();

    private final BooleanSupplier ready;
    private final Supplier<ShopManager> shops;
    private final Supplier<CurrencyManager> currencies;

    /** Se pide a EconomyAPI en cada llamada: sobrevive a un reload de Economy. */
    public static Shops open() {
        return new EconomyShops(EconomyAPI::isReady, () -> EconomyAPI.get().shops(), () -> EconomyAPI.get().currencies());
    }

    EconomyShops(BooleanSupplier ready, Supplier<ShopManager> shops, Supplier<CurrencyManager> currencies) {
        this.ready = ready;
        this.shops = shops;
        this.currencies = currencies;
    }

    @Override
    public boolean ready() {
        return ready.getAsBoolean();
    }

    @Override
    public List<Shop> of(UUID owner) {
        return ready() ? shops.get().byOwner(owner).stream().map(EconomyShops::view).toList() : List.of();
    }

    @Override
    public Optional<Shop> shop(UUID id) {
        return real(id).map(EconomyShops::view);
    }

    private Optional<PlayerShop> real(UUID id) {
        return ready() ? shops.get().get(id) : Optional.empty();
    }

    /** Lo escribe un jugador y se vuelve a leer como texto con formato: se quedan los colores, sin etiquetas y sin pasar de largo. */
    private static String safe(String name) {
        Component read = ComponentUtils.parse(name);
        String plain = PlainTextComponentSerializer.plainText().serialize(read);
        String text = plain.length() > MAX_NAME ? plain.substring(0, MAX_NAME) + "…" : COLOURS.serialize(read);
        return text.replace('<', '‹').replace('>', '›').replace('\n', ' ');
    }

    private static Shop view(PlayerShop s) {
        return new Shop(s.id(), s.ownerId(), safe(s.name()), s.isOpen(), s.listings().stream().map(l ->
                new Line(l, l.item(), l.displayName(), l.unitPrice(), l.isUnlimited() ? -1 : l.stock())).toList());
    }

    @Override
    public String price(UUID shop, double amount) {
        return real(shop).flatMap(s -> currencies.get().get(s.currencyId())).map(c -> c.format(amount))
                .orElseGet(() -> String.format(Locale.ROOT, "%.2f", amount));
    }

    @Override
    public Result buy(Player buyer, UUID shop, Object line, double seen, int quantity) {
        PlayerShop s = real(shop).orElse(null);
        if (s == null || !(line instanceof ShopListing l) || !s.listings().contains(l)) {
            return Result.GONE;
        }
        if (s.isOpen() && l.unitPrice() > seen) {
            return Result.PRICE_CHANGED;
        }
        return switch (shops.get().buy(buyer, s, l, quantity)) {
            case SUCCESS -> Result.SUCCESS;
            case OUT_OF_STOCK -> Result.OUT_OF_STOCK;
            case INSUFFICIENT_FUNDS -> Result.NO_MONEY;
            case SHOP_CLOSED -> Result.CLOSED;
            case INVENTORY_FULL -> Result.FULL;
            case SELLER_UNAVAILABLE -> Result.SELLER_UNAVAILABLE;
        };
    }

    @Override
    public int restock(UUID shop, List<ItemStack> goods, int max) {
        PlayerShop s = real(shop).orElse(null);
        if (s == null) {
            return 0;
        }
        int moved = 0;
        for (ItemStack stack : goods) {
            ShopListing line = s.listings().stream().filter(l -> !l.isUnlimited() && l.item().isSimilar(stack)).findFirst()
                    .orElse(null);
            int fits = line == null ? 0 : Math.min(stack.getAmount(), max - line.stock());
            if (fits > 0) {
                stack.setAmount(stack.getAmount() - fits);
                line.addStock(fits);
                moved += fits;
            }
        }
        if (moved > 0) {
            shops.get().save(s);
        }
        return moved;
    }
}
