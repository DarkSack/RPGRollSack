package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.contest.Contest;
import com.sack.rpgroll.cooking.contest.ContestService;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Recipe;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** El concurso abierto, o cómo quedó el último. */
public final class ContestMenu extends CookingMenu {

    static final String ID = "contest";
    static final int DISH = 4;
    static final int RANKING = 9;
    static final int YOURS = 22;
    static final int BACK = 27;
    static final int ENTER = 31;
    static final int MANAGE = 35;

    private boolean sure;

    public ContestMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("contest.title"), 4);
    }

    private ContestService service() {
        return s.contests();
    }

    private boolean admin() {
        return player.hasPermission(CookingServices.ADMIN);
    }

    @Override
    public void build() {
        clear();
        Optional<Contest> open = service().open();
        Contest contest = service().last().orElse(null);
        button(BACK, Material.BARRIER, "general.back");
        button(ENTER, Material.GOLD_INGOT, "contest.enter", open.isPresent()
                ? service().carried(player).map(q -> text("contest.carried", "quality", q)).orElseGet(() -> text("contest.carry_none")) : text("contest.none"));
        if (admin()) {
            List<Component> lore = open.isEmpty() ? List.of(text("contest.new_about")) : sure ? List.of(text("contest.end_about"), text("chef.confirm"))
                    : List.of(text("contest.end_about"));
            setItem(MANAGE, open.isEmpty() ? MenuIcons.icon(Material.WRITABLE_BOOK, text("contest.new"), lore)
                    : MenuIcons.icon(Material.RED_DYE, text("contest.end"), lore));
        }
        if (contest == null) {
            setItem(DISH, MenuIcons.icon(Material.GLASS_PANE, text(service().available() ? "contest.none" : "contest.unavailable"), List.of()));
            return;
        }
        setItem(DISH, MenuIcons.withLore(s.item(ItemRef.own(contest.dish()), 1), contest.closed() ? List.of(text("contest.over"))
                : List.of(text("contest.left", "time", span(contest.ends() - service().now())), text("contest.rules"), text("contest.rules_tie"))));
        for (int i = 0; i < Math.min(9, contest.ranking().size()); i++) {
            setItem(RANKING + i, icon(i, contest.ranking().get(i)));
        }
        contest.of(player.getUniqueId()).ifPresent(mine -> setItem(YOURS, MenuIcons.glow(icon(contest.ranking().indexOf(mine), mine))));
    }

    private ItemStack icon(int at, Contest.Entry entry) {
        return MenuIcons.icon(switch (at) {
            case 0 -> Material.GOLD_BLOCK;
            case 1 -> Material.IRON_BLOCK;
            case 2 -> Material.COPPER_BLOCK;
            default -> Material.PAPER;
        }, text("contest.place", "place", at + 1, "player", entry.name()), List.of(text("contest.quality", "quality", Quality.at(entry.quality()))));
    }

    @Override
    void clicked(int slot) {
        boolean confirmed = sure && slot == MANAGE;
        sure = false;
        if (slot == BACK) {
            new HubMenu(player, s).open();
        } else if (slot == ENTER) {
            s.lang().send(player, switch (service().enter(player)) {
                case OK -> "contest.entered";
                case NONE -> "contest.none";
                case NO_DISH -> "contest.carry_none";
                case NOT_BETTER -> "contest.not_better";
            });
            build();
        } else if (slot == MANAGE && admin()) {
            if (service().open().isEmpty()) {
                pick();
                return;
            }
            sure = !confirmed;
            if (confirmed) {
                service().finish();
            }
            build();
        }
    }

    private void pick() {
        List<Recipe> dishes = new ArrayList<>(s.content().recipes().stream().filter(r -> s.restaurants().sellable(r.output().id())).toList());
        new PickMenu(player, s, text("contest.pick"), dishes, r -> List.of(text("contest.choose")),
                r -> new ContestNewMenu(player, s, r.output().id()).open(), () -> new ContestMenu(player, s).open()).open();
    }

    /** Cada segundo: entran otros y se acaba el plazo. */
    public void tick() {
        build();
    }
}
