package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.order.Asks;
import com.sack.rpgroll.utilities.order.Way;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Las maneras de hacer una cosa en esa red; la elegida va primero desde esa terminal. */
final class WaysMenu extends OrderGui {
    static final String ID = "ways";
    private static final int PAGE = 45;
    static final int BACK = 46;
    static final int AUTO = 49;

    private final String key;
    private final List<Way> ways;
    /** Recibe el id elegido, o null para que elija sola. */
    private final Consumer<String> then;

    WaysMenu(Place at, String key, Consumer<String> then) {
        super(at, ID, at.lang().component("menu.ways.title"), 54);
        this.key = key;
        this.then = then;
        this.ways = kit.ways().get().making(key).stream().filter(kit.asks().can(player, terminal)).limit(PAGE).toList();
    }

    /** El nombre de la mesa o la máquina. */
    static String where(LangManager lang, Way w) {
        return w.kind() == Way.Kind.CRAFT ? lang.raw("menu.ways.crafting") : UtilitiesItems.typeName(lang, w.station());
    }

    @Override
    public void build() {
        fill(PAGE);
        String mine = Asks.preferred(terminal).get(key);
        for (int i = 0; i < ways.size(); i++) setItem(i, icon(ways.get(i), ways.get(i).id().equals(mine)));
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.back")).build());
        setItem(AUTO, button(Material.COMPARATOR, "menu.ways.auto"));
    }

    private ItemStack icon(Way w, boolean mine) {
        List<Component> lore = new ArrayList<>();
        for (Way.Need n : w.needs()) {
            lore.add(lang.component(n.keys().size() > 1 ? "menu.ways.need_any" : "menu.ways.need", "count", n.amount(), "item", name(kit, n.keys().getFirst())));
        }
        w.gives().forEach((k, n) -> lore.add(lang.component("menu.ways.gives", "count", n, "item", name(kit, k))));
        if (w.ticks() > 0) lore.add(lang.component("menu.plan.time", "time", time(Math.max(1, w.ticks() / 20))));
        if (w.energy() > 0) lore.add(lang.component("menu.plan.energy", "count", UtilitiesItems.number(w.energy())));
        lore.add(lang.component(mine ? "menu.plan.preferred" : "menu.ways.hint"));
        ItemStack icon = w.kind() == Way.Kind.CRAFT ? null : kit.station().apply(w.station());
        if (icon == null) return new ItemBuilder(Material.CRAFTING_TABLE).setName(Component.text(where(lang, w))).setLore(lore).build();
        ItemMeta meta = icon.getItemMeta();
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone() || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < ways.size()) then.accept(ways.get(raw).id());
        else if (raw == AUTO) then.accept(null);
        else if (raw == BACK) at.back().run();
    }
}
