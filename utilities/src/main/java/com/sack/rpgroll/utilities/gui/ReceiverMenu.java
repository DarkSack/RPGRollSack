package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;

/** El menú de un extremo que recibe: cuántos le envían y cuánto llegó. */
public final class ReceiverMenu extends InventoryGUI implements DeviceGui {
    private static final int SENDERS = 10;
    private static final int RECEIVED = 13;
    private static final int SIDE = 16;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    private static final int ACCESS = 26;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final CrossingMenu.Tools tools;

    /** @param device un extremo que recibe */
    public ReceiverMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, CrossingMenu.Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title("receiver", lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.tools = tools;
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
        if (CrossingMenu.twoWay(device)) {
            setItem(SIDE, CrossingMenu.side(lang, device));
        }
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        state();
    }

    private void state() {
        setItem(SENDERS, new ItemBuilder(Material.ENDER_EYE).setName(lang.component("menu.receiver.senders", "count",
                tools.crossings().senders(device).size())).setLore(List.of(lang.component("menu.receiver.senders_hint"))).build());
        setItem(RECEIVED, new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.receiver.received"))
                .setLore(CrossingMenu.moved(lang, tools.crossings(), device)).build());
    }

    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            state();
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        String why = DeviceMenu.invalid(player, device, index, access);
        if (why != null) {
            lang.send(player, why);
            close();
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (event.getRawSlot() == SIDE && CrossingMenu.twoWay(device)) {
            LinkType.flip(device);
            tools.relink().accept(device);
            tools.open().accept(player, device);
        } else if (event.getRawSlot() == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main, () -> tools.open().accept(player, device)).open();
        }
    }
}
