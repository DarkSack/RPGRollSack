package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.ContentEditor.Folder;
import com.sack.rpgroll.traders.reputation.Target;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/** Los datos de un comerciante. Lo que no sale aquí se cambia en su archivo, y el menú dice cuál es. */
public final class AdminTraderMenu extends InventoryGUI {

    static final String ID = "admin_trader";
    static final int INFO = 4;
    static final int NAME = 10;
    static final int FACTION = 11;
    static final int BOARD = 12;
    static final int TRADES = 13;
    static final int PLACE = 14;
    static final int RESTOCK = 15;
    static final int ENABLED = 16;
    static final int BACK = 22;

    private final TradersServices s;
    private final String id;
    private boolean sure; // ya pulsó una vez para apagarlo

    public AdminTraderMenu(Player player, TradersServices s, String id) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("editor.trader_title", "id", id)), 27);
        this.s = s;
        this.id = id;
    }

    @Override
    public void build() {
        clear();
        setItem(BACK, Edits.button(Material.ARROW, s.lang().component("hub.back")));
        TraderDef t = s.registry().any(id).orElse(null);
        if (t == null) { // alguien rompió o borró su archivo
            return;
        }
        setItem(INFO, MenuIcons.trader(s, t, List.of(s.lang().component("editor.id", "id", id),
                s.lang().component("editor.file", "file", s.editor().file(Folder.TRADERS, id).orElse("-")),
                s.lang().component("editor.file_only"))));
        setItem(NAME, Edits.button(Material.NAME_TAG, s.lang().component("editor.name"), now(t.displayName()),
                s.lang().component("editor.click_write")));
        setItem(FACTION, Edits.button(Material.WHITE_BANNER, s.lang().component("editor.faction"),
                now(t.faction() == null ? null : s.name(Target.faction(t.faction()))), s.lang().component("editor.click_next")));
        setItem(BOARD, Edits.button(Material.LECTERN, s.lang().component("editor.board"),
                now(t.board() == null ? null : ContractIcons.board(s, t.board())), s.lang().component("editor.click_next")));
        setItem(TRADES, Edits.button(Material.CHEST, s.lang().component("editor.trades"),
                s.lang().component("editor.trades_count", "count", s.registry().tradesOf(t).size() + s.registry().poolOf(t).size()),
                s.lang().component("editor.click_edit")));
        setItem(PLACE, Edits.button(Material.ARMOR_STAND, s.lang().component("editor.place"),
                s.lang().component("editor.place_lore")));
        setItem(RESTOCK, Edits.button(Material.HOPPER, s.lang().component("editor.restock"),
                s.lang().component("editor.restock_lore")));
        setItem(ENABLED, enabled(t));
    }

    private ItemStack enabled(TraderDef t) {
        return t.enabled() ? MenuIcons.icon(Material.LIME_DYE, s.lang().component("editor.switched_on"),
                List.of(s.lang().component(sure ? "editor.sure" : "editor.turn_off")))
                : MenuIcons.icon(Material.GRAY_DYE, s.lang().component("editor.switched_off"),
                List.of(s.lang().component("editor.turn_on")));
    }

    private Component now(String value) {
        return value == null ? s.lang().component("editor.none") : s.lang().component("editor.now", "value", value);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == BACK) {
            new AdminMenu(player, s, 0).open();
            return;
        }
        TraderDef t = s.registry().any(id).orElse(null);
        if (t == null) {
            return;
        }
        boolean confirmed = sure && slot == ENABLED;
        sure = false;
        switch (slot) {
            case NAME -> Edits.ask(s, player, "editor.ask_name", text -> {
                save(c -> c.set("display-name", text));
                new AdminTraderMenu(player, s, id).open();
            });
            case FACTION -> next("faction", t.faction(), s.registry().factions().stream().map(FactionDef::id).toList());
            case BOARD -> next("board", t.board(), s.contracts().settings().boards().keySet());
            case TRADES -> new AdminTradesMenu(player, s, id, false).open();
            case PLACE -> place(t);
            case RESTOCK -> restock(t);
            case ENABLED -> enable(t, confirmed);
            default -> {
            }
        }
    }

    private void save(Consumer<YamlConfiguration> change) {
        Edits.save(s, player, Folder.TRADERS, id, change);
    }

    /** El siguiente de {@code options}, pasando por «ninguno». */
    private void next(String field, String now, Collection<String> options) {
        List<String> all = new ArrayList<>();
        all.add(null);
        options.stream().sorted().forEach(all::add);
        save(c -> c.set(field, all.get((all.indexOf(now) + 1) % all.size())));
        build();
    }

    private void place(TraderDef t) {
        if (!Edits.allowed(s, player, "spawn")) {
            return;
        }
        if (!t.enabled()) {
            s.lang().send(player, "editor.is_off");
            return;
        }
        s.lang().send(player, s.spawns().place(t, player.getLocation()).isPresent() ? "admin.spawned" : "admin.spawn_failed",
                "trader", t.displayName());
    }

    private void restock(TraderDef t) {
        if (Edits.allowed(s, player, "restock")) {
            s.restock(t);
            s.lang().send(player, "admin.restocked", "trader", t.displayName());
        }
    }

    private void enable(TraderDef t, boolean confirmed) {
        if (!t.enabled() || confirmed) {
            if (Edits.allowed(s, player, "edit")) {
                Edits.saved(s, player, s.editor().enable(id, !t.enabled()));
            }
        } else {
            sure = true;
        }
        build();
    }
}
