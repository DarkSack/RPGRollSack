package com.sack.rpgroll.traders.stock;

import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderVisit;

import java.util.UUID;

/**
 * Ámbito de los usos: {@code player:<uuid>:<comerciante>}, {@code trader:<comerciante>[:<ejemplar>]}, {@code global}
 * o {@code unique:<uuid>}.
 */
public record StockKey(String value) {

    private static final int UUID_LENGTH = 36;

    public static StockKey of(TraderVisit visit, TradeDef trade, UUID player) {
        if (trade.kind() == TradeKind.UNIQUE) {
            return new StockKey("unique:" + player);
        }
        String trader = visit.trader().id();
        return new StockKey(switch (rule(visit, trade).scope()) {
            case PLAYER -> "player:" + player + ":" + trader;
            case TRADER -> "trader:" + trader + (visit.instance() == null ? "" : ":" + visit.instance());
            case GLOBAL -> "global";
        });
    }

    /** El del intercambio o, si no tiene, el de su comerciante. */
    static StockRule rule(TraderVisit visit, TradeDef trade) {
        return trade.stock() != null ? trade.stock() : visit.trader().stock();
    }

    /** ¿Es el ámbito de este comerciante, de cualquier jugador o de cualquiera de sus ejemplares? */
    boolean belongsTo(String traderId) {
        String own = "trader:" + traderId;
        return value.equals(own)
                || value.startsWith(own + ":") && value.length() == own.length() + 1 + UUID_LENGTH
                || value.startsWith("player:") && value.endsWith(":" + traderId)
                && value.length() == "player:".length() + UUID_LENGTH + 1 + traderId.length();
    }

    /** El ejemplar del que es este ámbito; null si no es de ninguno. */
    UUID instance() {
        int at = value.length() - UUID_LENGTH;
        if (!value.startsWith("trader:") || at <= "trader:".length() || value.charAt(at - 1) != ':') {
            return null;
        }
        try {
            return UUID.fromString(value.substring(at));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
