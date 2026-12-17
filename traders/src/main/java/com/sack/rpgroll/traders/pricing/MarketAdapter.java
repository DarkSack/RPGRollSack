package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.PriceDef;
import org.bukkit.Location;

import java.util.Optional;

/** El mercado que da los precios con {@code price.market}. Nunca lanza: si no responde, vacío. */
public interface MarketAdapter {

    MarketAdapter NONE = new MarketAdapter() {
        @Override
        public Optional<Reference> reference(PriceDef price, Location at) {
            return Optional.empty();
        }

        @Override
        public void record(PriceDef price, Direction direction, int times) {
        }
    };

    Optional<Reference> reference(PriceDef price, Location at);

    void record(PriceDef price, Direction direction, int times);
}
