package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Session;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Dónde están los cofres de un indexador, los más cercanos antes. Solo para su dueño. */
public final class IndexerChestsMenu extends InventoryGUI implements DeviceGui {
    private static final int PAGE = 45;
    private static final int PREV = 45;
    private static final int BACK = 49;
    private static final int NEXT = 53;

    private final Device device;
    private final LangManager lang;
    private final Session session;
    private final Runnable back;
    private final List<BlockPos> chests;
    private int page;

    IndexerChestsMenu(Player player, Device device, LangManager lang, Session session, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title("indexer_chests", lang.component("menu.indexer.chests_title")), 54);
        this.device = device;
        this.lang = lang;
        this.session = session;
        this.back = back;
        this.chests = session.chests();
    }

    @Override
    public Device device() {
        return device;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        for (int i = 0; i < PAGE && page * PAGE + i < chests.size(); i++) {
            BlockPos p = chests.get(page * PAGE + i);
            boolean far = session.stock().far(p);
            setItem(i, new ItemBuilder(far ? Material.ENDER_CHEST : Material.CHEST)
                    .setName(lang.component("menu.indexer.at", "world", p.world(), "x", p.x(), "y", p.y(), "z", p.z()))
                    .setLore(List.of(far ? lang.component("menu.indexer.is_far", "ago", ago(lang, session.seenAt(p))) : lang.component("menu.indexer.is_loaded"))).build());
        }
        if (page > 0) {
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        }
        if ((page + 1) * PAGE < chests.size()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        }
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.receivers.back"))
                .setLore(List.of(lang.component("menu.indexer.chests", "count", chests.size()))).build());
    }

    /** «hace 5 min» de un momento en milisegundos. */
    static Component ago(LangManager lang, long at) {
        long min = Math.max(0, System.currentTimeMillis() - at) / 60_000;
        if (min == 0) {
            return lang.component("menu.indexer.ago.now");
        }
        return min < 60 ? lang.component("menu.indexer.ago.minutes", "count", min)
                : min < 60 * 48 ? lang.component("menu.indexer.ago.hours", "count", min / 60)
                : lang.component("menu.indexer.ago.days", "count", min / (60 * 24));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int raw = event.getRawSlot();
        if (raw == BACK) {
            back.run();
        } else if (raw == PREV && page > 0) {
            page--;
            build();
        } else if (raw == NEXT && (page + 1) * PAGE < chests.size()) {
            page++;
            build();
        }
    }
}
