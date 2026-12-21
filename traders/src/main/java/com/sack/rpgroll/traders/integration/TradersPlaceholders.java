package com.sack.rpgroll.traders.integration;

import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.function.Function;

/**
 * {@code %rpgtraders_rep_<id>%}, {@code %rpgtraders_level_<id>%} (comerciante o facción) y
 * {@code %rpgtraders_contracts_active%}. Pueden pedirlos desde otro hilo (el chat, un marcador): aquí solo se lee.
 */
public final class TradersPlaceholders extends PlaceholderExpansion {

    private final String version;
    private final ReputationService reputation;
    private final ContractService contracts;

    public TradersPlaceholders(String version, ReputationService reputation, ContractService contracts) {
        this.version = version;
        this.reputation = reputation;
        this.contracts = contracts;
    }

    @Override
    public String getIdentifier() {
        return "rpgtraders";
    }

    @Override
    public String getAuthor() {
        return "Sack";
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    /** null = no existe, y PlaceholderAPI lo deja escrito como estaba. */
    @Override
    public String onPlaceholderRequest(Player player, String params) {
        if (player == null) {
            return "";
        }
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("contracts_active")) {
            return String.valueOf(contracts.activeCount(player.getUniqueId()));
        }
        if (key.startsWith("rep_")) {
            return of(key.substring("rep_".length()),
                    t -> String.valueOf((long) reputation.points(player.getUniqueId(), t)));
        }
        return key.startsWith("level_") ? of(key.substring("level_".length()),
                t -> reputation.level(player.getUniqueId(), t).name()) : null;
    }

    private String of(String id, Function<Target, String> value) {
        return reputation.target(id).map(value).orElse(null);
    }
}
