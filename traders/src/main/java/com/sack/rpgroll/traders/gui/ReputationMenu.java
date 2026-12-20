package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.ReputationSettings.Level;
import com.sack.rpgroll.traders.reputation.ReputationService.Standing;
import com.sack.rpgroll.traders.reputation.Target;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Cómo le cae el jugador a cada facción y a cada comerciante que conoce, de 45 en 45. */
public final class ReputationMenu extends InventoryGUI {

    static final String ID = "reputation";
    static final int PAGE = 45;
    static final int PREVIOUS = 45;
    static final int BACK = 49;
    static final int NEXT = 53;

    private final TradersServices s;
    private final int page;
    private List<Standing> standings = List.of();

    public ReputationMenu(Player player, TradersServices s, int page) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("reputation.title")), 54);
        this.s = s;
        this.page = Math.max(0, page);
    }

    private int from() {
        return Math.min(page, Math.max(0, standings.size() - 1) / PAGE) * PAGE;
    }

    @Override
    public void build() {
        clear();
        standings = s.reputation().standings(player.getUniqueId());
        int from = from();
        for (int i = 0; i < PAGE && from + i < standings.size(); i++) {
            setItem(i, entry(standings.get(from + i)));
        }
        if (standings.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("reputation.empty"), List.of()));
        }
        if (from > 0) {
            setItem(PREVIOUS, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.previous"), List.of()), TradersMenus.PREVIOUS));
        }
        if (from + PAGE < standings.size()) {
            setItem(NEXT, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.next"), List.of()), TradersMenus.NEXT));
        }
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.BARRIER, s.lang().component("hub.back"), List.of())));
    }

    private ItemStack entry(Standing standing) {
        ReputationSettings settings = s.reputation().settings();
        Level level = standing.level();
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("reputation.level", "level", level.name()));
        lore.add(s.lang().component("reputation.points", "points", (long) Math.floor(standing.points())));
        settings.next(level).ifPresent(next -> lore.add(s.lang().component("reputation.next", "points",
                (long) Math.ceil(next.from() - standing.points()), "level", next.name())));
        if (linked(standing.target())) {
            lore.add(s.lang().component("reputation.ascension"));
        } else if (level.discount() != 0) {
            lore.add(s.lang().component(level.discount() > 0 ? "reputation.discount" : "reputation.surcharge", "percent",
                    number(Math.abs(level.discount()) * 100)));
        }
        if (level.closed()) {
            lore.add(s.lang().component("shop.hostile"));
            if (settings.recoveryPerDay() > 0) {
                lore.add(s.lang().component("reputation.recovers", "points", number(settings.recoveryPerDay())));
            }
        }
        return MenuIcons.icon(level.icon(), s.lang().component("reputation.entry", "target",
                s.name(standing.target())), lore);
    }

    private boolean linked(Target target) {
        return target.kind() == Target.Kind.FACTION
                && s.registry().faction(target.id()).filter(s.reputation()::linked).isPresent();
    }

    private static String number(double n) {
        return BigDecimal.valueOf(n).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == PREVIOUS && from() > 0) {
            new ReputationMenu(player, s, page - 1).open();
        } else if (slot == NEXT && from() + PAGE < standings.size()) {
            new ReputationMenu(player, s, page + 1).open();
        } else if (slot == BACK) {
            new HubMenu(player, s).open();
        }
    }
}
