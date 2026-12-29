package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Plan.Step;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.Way;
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
import java.util.concurrent.Executor;

/** El menú de un procesador: su mesa, su energía y su pedido; al reunir, lo que falta; al trabajar, cada paso; al guardar, lo que lleva. */
public final class ProcessorMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "processor";
    private static final int PAGE = 45;
    private static final int PREV = 45;
    static final int TABLE = 46;
    static final int OUT = 47;
    static final int CANCEL = 48;
    static final int WHAT = 49;
    static final int STATE = 50;
    private static final int OWNER = 51;
    static final int ACCESS = 52;
    private static final int NEXT = 53;

    private final Device device;
    private final ProcessorType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final OrderGui.Kit kit;
    private int page;

    /** @param device uno de tipo {@link ProcessorType} */
    public ProcessorMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main, OrderGui.Kit kit) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.machine.title", "type", UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.type = (ProcessorType) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.kit = kit;
    }

    @Override
    public Device device() {
        return device;
    }

    private Orders orders() {
        return kit.orders();
    }

    @Override
    public void refreshEnergy() {
        if (!device.busy) build();
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) setItem(i, skin.filler(ItemBuilder.createFiller()));
        Order o = orders().of(device).orElse(null);
        List<ItemStack> rows = o == null ? List.of() : rows(o);
        page = Math.clamp(page, 0, Math.max(0, (rows.size() - 1) / PAGE));
        for (int i = 0; i < PAGE && page * PAGE + i < rows.size(); i++) setItem(i, rows.get(page * PAGE + i));
        if (page > 0) setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        if ((page + 1) * PAGE < rows.size()) setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        setItem(TABLE, table(o));
        setItem(STATE, DeviceMenu.infoItem(lang, device));
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        if (AccessMenu.canChange(player, device)) setItem(ACCESS, AccessMenu.button(lang, device));
        if (o == null) {
            setItem(WHAT, button(Material.LIME_DYE, "menu.processor.free"));
            return;
        }
        List<Component> about = new ArrayList<>(List.of(lang.component("menu.plan.amount", "count", UtilitiesItems.number(o.amount()))));
        about.addAll(OrderRows.about(lang, kit, o));
        if (orders().stuck(device)) about.add(lang.component("menu.processor.again_hint"));
        setItem(WHAT, OrderGui.thing(kit, o.key(), o.amount(), about));
        if (OrdersMenu.mayCancel(player, device, o, kit)) setItem(CANCEL, button(Material.BARRIER, "menu.processor.cancel"));
        if (o.state() == State.DELIVERING) setItem(OUT, button(Material.CHEST_MINECART, "menu.processor.out"));
    }

    private ItemStack button(Material icon, String key) {
        return new ItemBuilder(icon).setName(lang.component(key)).setLore(List.of(lang.component(key + "_hint"))).build();
    }

    private ItemStack table(Order o) {
        ItemStack in = device.inventory.get(ProcessorType.TABLE);
        if (kit.stacks().empty(in)) return button(Material.GLASS_PANE, "menu.processor.no_table");
        ItemMeta meta = in.getItemMeta(); // el inventario ya da una copia
        meta.lore(List.of(lang.component(o == null ? "menu.processor.table_hint" : "menu.processor.table_busy")));
        in.setItemMeta(meta);
        return in;
    }

    private List<ItemStack> rows(Order o) {
        List<ItemStack> out = new ArrayList<>();
        switch (o.state()) {
            case GATHERING -> o.want().forEach((k, n) -> out.add(OrderGui.thing(kit, k, n, List.of(lang.component("menu.processor.wants", "count", UtilitiesItems.number(n))))));
            case WORKING -> {
                for (int i = 0; i < o.steps().size(); i++) out.add(step(o, i));
            }
            case DELIVERING -> {
                for (int i = 0; i < ProcessorType.KINDS; i++) {
                    long n = device.bins.amount(i);
                    if (n == 0) continue;
                    ItemStack s = kit.stacks().withAmount(device.bins.item(i), (int) Math.min(n, kit.stacks().maxStack(device.bins.item(i))));
                    ItemMeta meta = s.getItemMeta();
                    meta.lore(List.of(lang.component("menu.indexer.total", "count", UtilitiesItems.number(n))));
                    s.setItemMeta(meta);
                    out.add(s);
                }
            }
        }
        return out;
    }

    private ItemStack step(Order o, int i) {
        Step s = o.steps().get(i);
        Way w = kit.ways().get().byId(s.way()).orElse(null);
        List<Component> lore = new ArrayList<>(List.of(lang.component(o.left(i) == 0 ? "menu.processor.step_done" : "menu.processor.step",
                "done", UtilitiesItems.number(o.done(i)), "times", UtilitiesItems.number(s.times()))));
        if (w == null) {
            lore.add(lang.component("menu.orders.why.recipe"));
            return new ItemBuilder(Material.PAPER).setName(Component.text(s.way())).setLore(lore).build();
        }
        lore.add(lang.component("menu.plan.row.where", "where", WaysMenu.where(lang, w)));
        String makes = w.gives().containsKey(o.key()) ? o.key() : PlanMenu.main(w);
        return OrderGui.thing(kit, makes, s.times() * w.gives().get(makes), lore);
    }

    private boolean gone() {
        String why = DeviceMenu.invalid(player, device, index, kit.canUse());
        if (why == null) return false;
        lang.send(player, why);
        close();
        return true;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (click != ClickType.LEFT && click != ClickType.RIGHT || gone()) {
            return;
        }
        switch (event.getRawSlot()) {
            case PREV -> page--;
            case NEXT -> page++;
            case TABLE -> {
                if (kit.stacks().empty(device.inventory.get(ProcessorType.TABLE))) return;
                if (!orders().takeTable(player, device)) lang.send(player, orders().free(device) ? "menu.indexer.why.full" : "menu.processor.busy");
            }
            case OUT -> {
                Order o = orders().of(device).orElse(null);
                if (o != null && o.state() == State.DELIVERING && !orders().takeOut(player, device)) lang.send(player, "menu.indexer.why.full");
            }
            case CANCEL -> {
                cancel();
                return;
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) new AccessMenu(player, device, lang, index, trust, main, this::reopen).open();
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }

    private void cancel() {
        Order o = orders().of(device).orElse(null);
        if (o == null || !OrdersMenu.mayCancel(player, device, o, kit)) return;
        new ConfirmMenu(player, lang, lang.component("menu.orders.cancel_question"), () -> {
            if (gone()) return;
            if (orders().of(device).orElse(null) == o && OrdersMenu.mayCancel(player, device, o, kit)) orders().cancel(device, player.getName());
            reopen();
        }, this::reopen).open();
    }

    private void reopen() {
        if (player.isConnected() && !gone()) open();
    }

    /** Un clic en una mesa tuya la pone. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType c = event.getClick();
        if (c != ClickType.LEFT && c != ClickType.RIGHT && c != ClickType.SHIFT_LEFT && c != ClickType.SHIFT_RIGHT || gone()) {
            return;
        }
        if (type.table(event.getCurrentItem()) == 0) return;
        if (!orders().putTable(player, device, event.getSlot())) lang.send(player, orders().free(device) ? "menu.processor.has_table" : "menu.processor.busy");
        build();
    }
}
