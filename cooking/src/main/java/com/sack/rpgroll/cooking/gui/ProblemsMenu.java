package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.registry.Problem;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Lo que está mal en los YAML. */
public final class ProblemsMenu extends PagedMenu<Problem> {

    static final String ID = "problems";
    static final int VALIDATE = 47;

    private List<Problem> problems;

    ProblemsMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("problems.title"));
        this.problems = s.content().problems();
    }

    @Override
    List<Problem> entries() {
        return problems;
    }

    @Override
    ItemStack icon(Problem p) {
        return MenuIcons.icon(p.level() == Problem.Level.ERROR ? Material.RED_DYE : Material.YELLOW_DYE, Component.text(p.where()),
                List.of(describe(s, p)));
    }

    /** El motivo en palabras. */
    public static Component describe(CookingServices s, Problem p) {
        Object[] args = new Object[p.args().size() * 2];
        for (int i = 0; i < p.args().size(); i++) {
            args[i * 2] = String.valueOf(i);
            args[i * 2 + 1] = Component.text(p.args().get(i)); // sale de un YAML: no se interpreta como formato
        }
        return s.lang().component("problem." + p.key(), args);
    }

    @Override
    String empty() {
        return "problems.none";
    }

    @Override
    void extras() {
        button(VALIDATE, Material.SPYGLASS, "problems.validate", text("problems.validate_about"));
    }

    @Override
    void extraClicked(int slot) {
        if (slot == VALIDATE && player.hasPermission(CookingServices.ADMIN)) {
            problems = s.reload().get();
            restart();
        }
    }

    @Override
    void chosen(Problem p) {
    }

    @Override
    void back() {
        new AdminMenu(player, s).open();
    }
}
