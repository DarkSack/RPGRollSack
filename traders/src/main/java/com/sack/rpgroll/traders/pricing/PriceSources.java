package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.Location;

/** Con {@code price.market}, el mercado de Economy; si no hay o no responde, {@code price.base} con la demanda propia. */
public final class PriceSources implements PricingService.References {

    private final DemandService demand;
    private MarketAdapter market = MarketAdapter.NONE;

    public PriceSources(DemandService demand) {
        this.demand = demand;
    }

    /** Se elige un tick después de arrancar, con la moneda. */
    public void market(MarketAdapter market) {
        this.market = market;
    }

    @Override
    public Reference of(TraderDef trader, TradeDef trade, Location at) {
        return market.reference(trade.price(), at).orElseGet(() -> demand.reference(trader.id(), trade));
    }

    @Override
    public void record(TraderDef trader, TradeDef trade, int times) {
        if (market.reference(trade.price(), null).isPresent()) {
            market.record(trade.price(), trade.direction(), times);
        } else {
            demand.record(trader.id(), trade.id(), times);
        }
    }
}
