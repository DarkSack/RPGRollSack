package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Las últimas operaciones de un jugador: qué dio, qué recibió, con quién y cuándo. */
public final class HistoryMenu extends InventoryGUI {

    static final String ID = "history";
    static final int PAGE = 45;
    static final int BACK = 49;

    private final TradersServices s;
    private final UUID of;

    /** @param of de quién; si no es quien mira, lo abrió un admin */
    public HistoryMenu(Player player, TradersServices s, UUID of) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("history.title")), 54);
        this.s = s;
        this.of = of;
    }

    private boolean own() {
        return of.equals(player.getUniqueId());
    }

    @Override
    public void build() {
        clear();
        setItem(BACK, TradersMenus.skin().button(MenuIcons.icon(own() ? Material.ARROW : Material.BARRIER,
                s.lang().component(own() ? "hub.back" : "shop.back"), List.of())));
        s.whenLoaded(s.store().history(of, PAGE), player, this::show);
    }

    private void show(List<JournalRow> rows) {
        for (int i = 0; i < rows.size(); i++) {
            setItem(i, icon(rows.get(i)));
        }
        if (rows.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("history.empty"), List.of()));
        }
    }

    private ItemStack icon(JournalRow r) {
        List<ItemStack> taken = s.stacks(r.taken());
        List<ItemStack> results = s.stacks(r.results());
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("history.with", "trader", with(s, r.trader())));
        if (r.money() > 0) {
            lore.add(s.lang().component("history.paid", "money", s.currency().get().format(r.currency(), r.money())));
        }
        list(lore, "history.gave", taken);
        if (r.money() < 0) {
            lore.add(s.lang().component("history.earned", "money", s.currency().get().format(r.currency(), -r.money())));
        }
        list(lore, "history.received", results);
        lore.add(s.lang().component("history.ago", "time", MenuIcons.ago(r.createdAt())));
        lore.add(s.lang().component("history.state", "state", r.state()));
        if (r.trader().startsWith(ContractService.JOURNAL_PREFIX)) {
            return contract(s, r.trade(), lore);
        }
        ItemStack shown = !results.isEmpty() ? results.get(0) : taken.isEmpty() ? null : taken.get(0);
        return shown == null ? MenuIcons.icon(Material.PAPER, trade(r.trade()), lore) : MenuIcons.withLore(shown, lore);
    }

    private void list(List<Component> lore, String title, List<ItemStack> stacks) {
        if (!stacks.isEmpty()) {
            lore.add(s.lang().component(title));
            Map<ItemStack, Integer> sums = new LinkedHashMap<>();
            for (ItemStack i : stacks) {
                ItemStack same = sums.keySet().stream().filter(i::isSimilar).findFirst().orElse(i);
                sums.merge(same, i.getAmount(), Integer::sum);
            }
            sums.forEach((stack, amount) -> lore.add(MenuIcons.line(s, stack, amount)));
        }
    }

    /** Un encargo cumplido o un sorteo de tablero. */
    static ItemStack contract(TradersServices s, String id, List<Component> lore) {
        if (id.equals(ContractService.REROLL)) {
            return MenuIcons.icon(Material.ENDER_EYE, s.lang().component("history.reroll"), lore);
        }
        Optional<ContractDef> contract = s.contracts().settings().contract(id);
        return MenuIcons.icon(contract.map(ContractDef::icon).orElse(Material.PAPER),
                ComponentUtils.parse(contract.map(ContractDef::name).orElse(id)), lore);
    }

    /** El nombre de aquel con quien fue: un comerciante, aunque esté apagado, o un tablero. */
    static String with(TradersServices s, String id) {
        return id.startsWith(ContractService.JOURNAL_PREFIX)
                ? ContractIcons.board(s, id.substring(ContractService.JOURNAL_PREFIX.length()))
                : s.registry().any(id).map(TraderDef::displayName).orElse(id);
    }

    /** Sin ítems que enseñar, lo que se comerciaba; el id si ya no existe. */
    private Component trade(String id) {
        return s.registry().trade(id).flatMap(HistoryMenu::shown).map(ref -> MenuIcons.name(s, ref.ref()))
                .orElseGet(() -> Component.text(id));
    }

    private static Optional<ItemStackDef> shown(TradeDef trade) {
        return trade.result().stream().findFirst().or(() -> trade.costs().stream().findFirst());
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (MenuIcons.leftClick(event) && event.getRawSlot() == BACK) {
            if (own()) {
                new HubMenu(player, s).open();
            } else {
                close();
            }
        }
    }
}
