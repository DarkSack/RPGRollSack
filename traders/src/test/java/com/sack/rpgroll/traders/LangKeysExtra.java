package com.sack.rpgroll.traders;

import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.contract.ContractType;
import com.sack.rpgroll.traders.stall.Shops;
import com.sack.rpgroll.traders.storage.ContractState;
import com.sack.rpgroll.traders.storage.JournalState;
import com.sack.rpgroll.traders.trade.TradeOutcome;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Claves que el código arma en tiempo de ejecución (por ejemplo, con el nombre de un enum). */
final class LangKeysExtra {

    static final Set<String> KEYS = new TreeSet<>();

    static {
        KEYS.addAll(Set.of("prompt.footer", "prompt.cancel_keyword", "prompt.cancelled")); // los usa ChatPromptManager
        for (TradeOutcome o : TradeOutcome.values()) {
            KEYS.add("outcome." + o.name().toLowerCase(Locale.ROOT));
        }
        for (ContractOutcome o : ContractOutcome.values()) {
            KEYS.add(o.langKey());
        }
        for (ContractState s : ContractState.values()) {
            if (s != ContractState.ACTIVE) {
                KEYS.add("contract.closed." + s.name().toLowerCase(Locale.ROOT));
            }
        }
        for (ContractType t : ContractType.values()) {
            KEYS.add("enum.ContractType." + t.name());
        }
        for (Shops.Result r : Shops.Result.values()) {
            KEYS.add("stall.result." + r.name().toLowerCase(Locale.ROOT));
        }
        for (JournalState s : JournalState.values()) {
            KEYS.add("enum.JournalState." + s.name());
        }
        for (String season : List.of("spring", "summer", "autumn", "winter")) {
            KEYS.add("season." + season);
        }
    }

    private LangKeysExtra() {
    }
}
