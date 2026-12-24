package com.sack.rpgroll.extras.travel;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.extras.ExtrasMenus;
import com.sack.rpgroll.extras.travel.Warps.Warp;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * /warps: los warps en un menú, para viajar con un clic en vez de escribir el nombre. Pensado para
 * Bedrock, donde escribir un comando cuesta; por eso también crea uno con el nombre del jugador.
 */
class WarpsGUI extends InventoryGUI {

    static final String ID = "warps";
    static final int SIZE = 54;
    static final int PAGE_SIZE = 45;
    static final int PREVIOUS_SLOT = 45;
    static final int CREATE_SLOT = 49;
    static final int NEXT_SLOT = 53;

    private final WarpCommand command;
    private final LangManager lang;
    private final List<Warp> warps = new ArrayList<>();
    private int page;

    WarpsGUI(Player player, Iterable<Warp> all, WarpCommand command, LangManager lang) {

        super(player, ExtrasMenus.title(ID, lang.component("warp.menu_title")), SIZE);

        this.command = command;
        this.lang = lang;
        all.forEach(warps::add);
    }

    private int pages() {
        return Math.max(1, (warps.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public void build() {

        clear();

        int first = page * PAGE_SIZE;
        for (int i = first; i < Math.min(warps.size(), first + PAGE_SIZE); i++) {

            Warp warp = warps.get(i);
            boolean mine = warp.owner().equals(player.getUniqueId());

            setItem(i - first, new ItemBuilder(mine ? Material.ENDER_EYE : Material.ENDER_PEARL)
                    .setName(lang.component("warp.menu_entry", "warp", warp.name()))
                    .setLore(lang.component("warp.menu_owner", "owner", warp.ownerName()),
                            lang.component("warp.menu_click"))
                    .build());
        }

        if (page > 0) {
            setItem(PREVIOUS_SLOT, arrow("previous", ExtrasMenus.PREVIOUS));
        }
        if (page + 1 < pages()) {
            setItem(NEXT_SLOT, arrow("next", ExtrasMenus.NEXT));
        }

        setItem(CREATE_SLOT, new ItemBuilder(Material.OAK_SIGN)
                .setName(lang.component("warp.menu_create"))
                .setLore(lang.component("warp.menu_create_lore"))
                .build());
    }

    private ItemStack arrow(String key, String model) {
        return ExtrasMenus.drawn(new ItemBuilder(Material.ARROW)
                .setName(lang.component("page." + key))
                .setLore(lang.component("page.current", "page", page + 1, "pages", pages()))
                .build(), model);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int index = page * PAGE_SIZE + slot;

        if (slot >= 0 && slot < PAGE_SIZE) {
            if (index < warps.size()) {
                close();
                command.travel(player, warps.get(index).name());
            }
        } else if (slot == CREATE_SLOT) {
            close();
            command.createHere(player);
        } else if (slot == PREVIOUS_SLOT && page > 0) {
            page--;
            build();
        } else if (slot == NEXT_SLOT && page + 1 < pages()) {
            page++;
            build();
        }
    }

}
