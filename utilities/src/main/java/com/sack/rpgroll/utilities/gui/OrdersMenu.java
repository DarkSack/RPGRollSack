package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Los procesadores de la red de una terminal y lo que hace cada uno. */
final class OrdersMenu extends OrderGui {
    static final String ID = "orders";
    private static final int PAGE = 45;
    static final int BACK = 46;

    private List<Device> shown = List.of();

    OrdersMenu(Place at) {
        super(at, ID, at.lang().component("menu.orders.title"), 54);
    }

    @Override
    void read() {
        build();
    }

    @Override
    public void build() {
        fill(PAGE);
        shown = kit.orders().processors(terminal).stream().limit(PAGE).toList();
        for (int i = 0; i < shown.size(); i++) setItem(i, icon(shown.get(i)));
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.back")).build());
    }

    private ItemStack icon(Device d) {
        Order o = kit.orders().of(d).orElse(null);
        if (o == null) {
            ItemStack icon = kit.station().apply(d.type.id());
            if (icon == null) return new ItemBuilder(Material.LIME_DYE).setName(lang.component("menu.orders.free")).setLore(List.of()).build();
            ItemMeta meta = icon.getItemMeta();
            meta.lore(List.of(lang.component("menu.orders.free")));
            icon.setItemMeta(meta);
            return icon;
        }
        List<Component> lore = new ArrayList<>(List.of(lang.component("menu.plan.amount", "count", UtilitiesItems.number(o.amount()))));
        lore.addAll(OrderRows.about(lang, kit, o));
        if (mayAgain(d, o)) lore.add(lang.component("menu.orders.again_hint"));
        if (mayCancel(player, d, o, kit)) lore.add(lang.component("menu.orders.cancel_hint"));
        return thing(o.key(), o.amount(), lore);
    }

    /** Solo quien lo pidió: el resto sale de lo que esa persona puede tocar. */
    private boolean mayAgain(Device d, Order o) { return o.requester().equals(player.getUniqueId()) && kit.orders().stuck(d); }

    /** Quien lo pidió, o quien puede usar el procesador. */
    static boolean mayCancel(Player p, Device d, Order o, Kit kit) {
        return !o.cancelled() && (o.requester().equals(p.getUniqueId()) || kit.canUse().test(p, d));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (gone() || click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw == BACK) at.back().run();
        else if (raw >= 0 && raw < shown.size() && click == ClickType.RIGHT) cancel(shown.get(raw));
        else if (raw >= 0 && raw < shown.size()) {
            Device d = shown.get(raw);
            kit.orders().of(d).filter(o -> mayAgain(d, o)).ifPresent(o -> new PlanMenu(at.back(this::again), d, o).open());
        }
    }

    private void cancel(Device d) {
        Order o = kit.orders().of(d).orElse(null);
        if (o == null || !mayCancel(player, d, o, kit)) return;
        new ConfirmMenu(player, lang, lang.component("menu.orders.cancel_question"), () -> {
            // Entre abrir la pregunta y el «sí» pudo acabar y empezar otro
            if (kit.orders().of(d).orElse(null) == o && mayCancel(player, d, o, kit)) kit.orders().cancel(d, player.getName());
            again();
        }, this::again).open();
    }
}
