package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.chef.ChefMoney;
import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.model.Specialty;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Las seis especialidades. Elegir pide un segundo clic: cambiar después cuesta. */
public final class SpecialtyMenu extends CookingMenu {

    static final String ID = "specialty";
    /** Una por {@link Specialty}, en su orden. */
    static final List<Integer> SLOTS = List.of(10, 11, 12, 14, 15, 16);
    static final int BACK = 22;

    /** La que pulsó una vez, o null. */
    private Specialty pending;

    public SpecialtyMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("chef.specialty_title"), 3);
    }

    private static Material icon(Specialty specialty) {
        return switch (specialty) {
            case BAKERY -> Material.BREAD;
            case GRILL -> Material.COOKED_BEEF;
            case STEWS -> Material.RABBIT_STEW;
            case PASTRY -> Material.CAKE;
            case DRINKS -> Material.HONEY_BOTTLE;
            case FIELD -> Material.GOLDEN_HOE;
        };
    }

    private Chef chef() {
        return s.cooks().of(player);
    }

    private boolean ready() {
        ChefRules rules = s.cooks().chefs().rules();
        return rules.level(chef().xp) >= rules.specialtyLevel();
    }

    /** Lo que costaría ahora; 0 si es la primera o no hay economía. */
    private double cost() {
        return chef().specialty == null || !ChefMoney.available() ? 0 : s.cooks().chefs().rules().specialtyCost();
    }

    @Override
    public void build() {
        clear();
        for (Specialty specialty : Specialty.values()) {
            boolean current = chef().specialty == specialty;
            List<Component> lore = new ArrayList<>(List.of(text(specialty == Specialty.FIELD ? "chef.bonus_field" : "chef.bonus")));
            if (current) {
                lore.add(text("chef.yours"));
            } else if (!ready()) {
                lore.add(text("chef.specialty_level", "level", s.cooks().chefs().rules().specialtyLevel()));
            } else {
                double cost = cost();
                lore.add(cost > 0 ? text("chef.change", "cost", ChefMoney.format(cost)) : text("chef.choose"));
                if (pending == specialty) {
                    lore.add(text("chef.confirm"));
                }
            }
            ItemStack item = MenuIcons.icon(icon(specialty), text("enum.Specialty." + specialty.name()), lore);
            setItem(SLOTS.get(specialty.ordinal()), current ? MenuIcons.glow(item) : item);
        }
        button(BACK, Material.BARRIER, "general.back");
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new ProfileMenu(player, s).open();
            return;
        }
        int at = SLOTS.indexOf(slot);
        if (at < 0 || chef().specialty == Specialty.values()[at] || !ready()) {
            return;
        }
        Specialty chosen = Specialty.values()[at];
        if (pending != chosen) {
            pending = chosen;
        } else if (cost() > 0 && !ChefMoney.take(player, cost())) {
            s.lang().send(player, "chef.no_money", "cost", ChefMoney.format(cost()));
        } else {
            pending = null;
            s.cooks().chefs().specialize(player.getUniqueId(), chosen);
            s.lang().send(player, "chef.chosen", "specialty", chosen);
        }
        build();
    }
}
