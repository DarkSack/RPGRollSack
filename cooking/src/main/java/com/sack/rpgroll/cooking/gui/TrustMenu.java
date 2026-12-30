package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.station.Station;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Las personas de confianza de una despensa: un clic en quien está cerca lo añade y otro lo quita. */
public final class TrustMenu extends PagedMenu<Map.Entry<UUID, String>> {

    static final String ID = "trust";

    private final Station pantry;

    TrustMenu(Player player, CookingServices s, Station pantry) {
        super(player, s, ID, s.lang().component("pantry.trust_title"));
        this.pantry = pantry;
    }

    private boolean trusted(UUID id) {
        return pantry.state().trusted().containsKey(id);
    }

    @Override
    List<Map.Entry<UUID, String>> entries() {
        List<Map.Entry<UUID, String>> out = new ArrayList<>(pantry.state().trusted().entrySet());
        for (Player other : player.getWorld().getPlayers()) {
            if (player.canSee(other) && !trusted(other.getUniqueId()) && !other.getUniqueId().equals(pantry.state().owner())) {
                out.add(Map.entry(other.getUniqueId(), other.getName()));
            }
        }
        return out;
    }

    @Override
    ItemStack icon(Map.Entry<UUID, String> who) {
        boolean trusted = trusted(who.getKey());
        ItemStack item = MenuIcons.icon(trusted ? Material.PLAYER_HEAD : Material.SKELETON_SKULL, text("general.value", "value", who.getValue()),
                List.of(text(trusted ? "pantry.trusted" : "pantry.not_trusted")));
        return trusted ? MenuIcons.glow(item) : item;
    }

    @Override
    String empty() {
        return "pantry.nobody";
    }

    @Override
    void chosen(Map.Entry<UUID, String> who) {
        if (!s.stations().trust(player, pantry, who.getKey(), trusted(who.getKey()) ? null : who.getValue())) {
            s.lang().send(player, "pantry.only_owner");
        }
        build();
    }

    @Override
    void back() {
        if (s.stations().allowed(player, pantry)) {
            new PantryMenu(player, s, pantry).open();
        } else {
            close();
        }
    }
}
