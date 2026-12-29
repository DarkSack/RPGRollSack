package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.chef.Unlocks;
import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.ItemRef;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Los desafíos: cuánto lleva de cada uno y qué receta abre. */
public final class ChallengesMenu extends CookingMenu {

    static final String ID = "challenges";
    /** Los que caben. */
    static final int SHOWN = 27;
    static final int BACK = 31;

    public ChallengesMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("chef.challenges_title"), 4);
    }

    @Override
    public void build() {
        clear();
        int slot = 0;
        for (Challenge challenge : s.content().challenges().stream().limit(SHOWN).toList()) {
            setItem(slot++, icon(challenge));
        }
        button(BACK, Material.BARRIER, "general.back");
    }

    private ItemStack icon(Challenge challenge) {
        Unlocks unlocks = s.cooks().chefs().unlocks();
        Chef chef = s.cooks().of(player);
        boolean done = unlocks.done(challenge, chef);
        List<Component> lore = new ArrayList<>();
        lore.add(challenge.dish() != null ? text("chef.goal_dish", "dish", s.name(ItemRef.own(challenge.dish())), "count", challenge.count())
                : challenge.quality() != null ? text("chef.goal_quality", "quality", challenge.quality(), "count", challenge.count())
                : text("chef.goal_dishes", "count", challenge.count()));
        lore.add(done ? text("chef.done") : text("chef.progress", "count", unlocks.progress(challenge, chef), "total", challenge.count()));
        List<Component> opens = s.content().recipes().stream().filter(r -> r.unlock() != null && challenge.id().equals(r.unlock().challenge()))
                .map(r -> s.name(r.output())).toList();
        if (!opens.isEmpty()) {
            lore.add(text("chef.opens", "list", list(opens)));
        }
        ItemStack item = MenuIcons.icon(done ? Material.GOLD_INGOT : challenge.dish() != null ? Material.IRON_INGOT
                : challenge.quality() != null ? Material.AMETHYST_SHARD : Material.PAPER, text("chef.challenge", "name", challenge.name(s.language().get())), lore);
        return CookingMenus.model(done ? MenuIcons.glow(item) : item, done ? "medal" : "medal_off");
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new ProfileMenu(player, s).open();
        }
    }
}
