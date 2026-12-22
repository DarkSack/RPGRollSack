package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.economy.api.EconomyAPI;
import com.sack.rpgroll.economy.market.MarketEngine;
import com.sack.rpgroll.economy.market.MarketProduct;
import com.sack.rpgroll.economy.market.MarketProductManager;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.PriceDef;
import org.bukkit.Location;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** El mercado de RPGRoll-Economy. Solo se carga si el plugin está activo. */
public final class EconomyMarket implements MarketAdapter {

    private final Supplier<MarketProductManager> products;
    private final Supplier<MarketEngine> engine;
    private final UnaryOperator<String> currencyId;
    private final Consumer<String> warn;
    private final Set<String> warned = new HashSet<>();

    /** Se pide a EconomyAPI en cada llamada: sobrevive a un reload de Economy. */
    public EconomyMarket(UnaryOperator<String> currencyId, Consumer<String> warn) {
        this(() -> EconomyAPI.get().market(), () -> EconomyAPI.get().marketEngine(), currencyId, warn);
    }

    EconomyMarket(Supplier<MarketProductManager> products, Supplier<MarketEngine> engine,
                  UnaryOperator<String> currencyId, Consumer<String> warn) {
        this.products = products;
        this.engine = engine;
        this.currencyId = currencyId;
        this.warn = warn;
    }

    @Override
    public Optional<Reference> reference(PriceDef price, Location at) {
        if (price.market() == null) {
            return Optional.empty();
        }
        try {
            MarketProduct p = products.get().get(price.market()).orElse(null);
            if (p == null) {
                return unusable(price, "no existe en el mercado de Economy");
            }
            if (!currencyId.apply(price.currency()).equals(currencyId.apply(p.currencyId()))) {
                return unusable(price, "se vende en otra moneda (" + p.currencyId() + ")");
            }
            double here = engine.get().price(p, at);
            double anywhere = engine.get().price(p);
            double place = anywhere > 0 ? here / anywhere : 1; // región y estación
            return Optional.of(new Reference(p.basePrice() * place * price.marketUnits(),
                    here * price.marketUnits(), true));
        } catch (RuntimeException e) {
            return Optional.empty(); // Economy recargando o apagado: manda price.base
        }
    }

    private Optional<Reference> unusable(PriceDef price, String why) {
        if (warned.add(price.market() + "|" + price.currency())) {
            warn.accept("price.market: " + price.market() + " " + why + "; se usa price.base.");
        }
        return Optional.empty();
    }

    /** Una sola llamada por operación: cada una escribe el archivo entero de Economy. */
    @Override
    public void record(PriceDef price, Direction direction, int times) {
        double units = (double) price.marketUnits() * times;
        try {
            if (direction == Direction.SELL_TO_PLAYER) {
                engine.get().recordBuy(price.market(), units);
            } else {
                engine.get().recordSell(price.market(), units);
            }
        } catch (RuntimeException e) {
            warn.accept("No se pudo apuntar en el mercado de Economy: " + e);
        }
    }
}
