package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.store.MonitorType.Signal;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;

/** El menú de un monitor: qué mira, cuánto hay y cuándo da señal. */
public final class MonitorMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "monitor";
    static final int WHAT = 10;
    static final int SEEN = 12;
    static final int SIGNAL = 14;
    static final int AT = 16;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    private static final int ACCESS = 26;

    private final Device device;
    private final MonitorType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Stacks stacks;
    private final TextDialog.Ask ask;

    /** @param device uno de tipo {@link MonitorType} */
    public MonitorMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Stacks stacks, TextDialog.Ask ask) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.type = (MonitorType) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.stacks = stacks;
        this.ask = ask;
    }

    @Override
    public Device device() {
        return device;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        repaint();
    }

    private void repaint() {
        ItemStack what = type.what(device);
        boolean none = stacks.empty(what);
        setItem(WHAT, none ? new ItemBuilder(Material.GLASS_PANE).setName(lang.component("menu.monitor.none"))
                .setLore(List.of(lang.component("menu.monitor.pick_hint"))).build() : what);
        long n = type.number(device, 0);
        setItem(SEEN, new ItemBuilder(Material.SPYGLASS).setName(none || n < 0 ? lang.component("menu.monitor.unseen")
                : lang.component("menu.monitor.seen", "count", UtilitiesItems.number(n)))
                .setLore(none ? List.of() : List.of(lang.component("menu.monitor.clear_hint"))).build());
        Signal s = MonitorType.signal(device);
        setItem(SIGNAL, new ItemBuilder(switch (s) {
            case OFF -> Material.GUNPOWDER;
            case ABOVE -> Material.REDSTONE;
            case BELOW -> Material.REDSTONE_TORCH;
        }).setName(lang.component("menu.monitor.signal_" + (s == Signal.OFF ? "none" : s.name().toLowerCase(Locale.ROOT)), "count", UtilitiesItems.number(MonitorType.at(device))))
                .setLore(List.of(lang.component("menu.detector.change"))).build());
        setItem(AT, new ItemBuilder(Material.REPEATER).setName(lang.component("menu.monitor.at", "count", UtilitiesItems.number(MonitorType.at(device))))
                .setLore(List.of(lang.component("menu.monitor.at_hint"))).build());
        setItem(INFO, DeviceMenu.infoItem(lang, device));
    }

    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            repaint();
        }
    }

    private boolean gone() {
        String why = DeviceMenu.invalid(player, device, index, access);
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType c = event.getClick();
        if (c != ClickType.LEFT && c != ClickType.RIGHT || gone()) {
            return;
        }
        switch (event.getRawSlot()) {
            case WHAT -> {
                if (c == ClickType.RIGHT) {
                    type.pick(device, stacks.air());
                }
            }
            case SIGNAL -> type.cycle(device, c == ClickType.LEFT ? 1 : -1);
            case AT -> {
                ask.text(player, "menu.monitor.ask", new ItemBuilder(Material.REPEATER).build(), String.valueOf(MonitorType.at(device)), this::at);
                return;
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main, this::open).open();
                }
                return;
            }
            default -> {
                return;
            }
        }
        repaint();
    }

    /** Un clic en algo tuyo lo elige, sin gastarlo. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType c = event.getClick();
        if (c != ClickType.LEFT && c != ClickType.RIGHT || stacks.empty(event.getCurrentItem()) || gone()) {
            return;
        }
        if (!type.pick(device, event.getCurrentItem())) {
            lang.send(player, "menu.monitor.too_big");
        }
        repaint();
    }

    private void at(String text) {
        if (gone()) {
            return;
        }
        String digits = text.replaceAll("[\\s.,']", ""); // 10.000 o 10,000
        if (digits.matches("[0-9]{1,15}")) {
            type.at(device, Long.parseLong(digits));
        } else {
            lang.send(player, "menu.monitor.not_a_number");
        }
        if (GUIListener.getActiveGUI(player) == this) {
            repaint();
        } else {
            open();
        }
    }
}
