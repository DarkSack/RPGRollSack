package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.disk.Disk;
import com.sack.rpgroll.utilities.disk.DiskItems;
import com.sack.rpgroll.utilities.disk.DriveClicks;
import com.sack.rpgroll.utilities.disk.DriveClicks.Did;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.StorePriority;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** El menú de una unidad: sus ocho discos, qué admite, con qué prioridad y recogerla. */
public final class DriveMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "drive";
    /** Los huecos de los discos: dos filas de cuatro. */
    static final int[] DISKS = {1, 2, 3, 4, 10, 11, 12, 13};
    static final int STATE = 6;
    static final int TOTAL = 15;
    static final int FILTER = 18;
    static final int PRIORITY = 19;
    static final int PICK = 20;
    private static final int OWNER = 22;
    private static final int INFO = 23;
    static final int ACCESS = 26;

    /**
     * Lo que necesita de su plugin.
     *
     * @param filter abre sus marcas y vuelve al menú
     * @param pick   la rompe si quien lo pide puede, y si no, se lo dice
     */
    public record Tools(DriveClicks clicks, DiskItems items, BiConsumer<DriveMenu, Runnable> filter, BiConsumer<Player, Device> pick) {}

    private final Device device;
    private final DriveType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Tools tools;

    public DriveMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.type = (DriveType) device.type;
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
        refreshEnergy();
        setItem(FILTER, button(Material.HOPPER, "filter"));
        setItem(PRIORITY, DrawerMenu.priorityItem(lang, StorePriority.of(device)));
        setItem(PICK, button(Material.CHEST_MINECART, "pick"));
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
    }

    private ItemStack button(Material icon, String key) {
        return new ItemBuilder(icon).setName(lang.component("menu.drive." + key)).setLore(List.of(lang.component("menu.drive." + key + "_hint"))).build();
    }

    /** Los discos, la energía y el total, al día. */
    @Override
    public void refreshEnergy() {
        if (device.busy) {
            return;
        }
        long used = 0;
        long bytes = 0;
        for (int i = 0; i < DriveType.DISKS; i++) {
            String kind = type.kind(device, i);
            Disk in = type.disk(device, i).orElse(null);
            setItem(DISKS[i], icon(i, kind, in));
            used += in == null ? 0 : in.used();
            bytes += kind == null ? 0 : type.bytes(kind);
        }
        setItem(TOTAL, new ItemBuilder(Material.BOOK).setName(lang.component("menu.drive.total")).setLore(List.of(
                lang.component("item.disk.bytes", "used", UtilitiesItems.number(used), "bytes", UtilitiesItems.number(bytes)))).build());
        setItem(STATE, stateItem());
    }

    private ItemStack stateItem() {
        String state = !type.open(device) ? "loading" : device.state() == DeviceState.NO_ENERGY ? "no_energy" : type.works(device) ? "running" : "starting";
        return new ItemBuilder(state.equals("running") ? Material.REDSTONE_TORCH : Material.REDSTONE).setName(lang.component("menu.drive." + state)).setLore(List.of(
                lang.component("menu.device.energy", "stored", UtilitiesItems.number(EnergySpec.stored(device)), "capacity", UtilitiesItems.number(type.energy().capacity())),
                lang.component("menu.drive.cost", "cost", UtilitiesItems.number(type.perTick(device))))).build();
    }

    private ItemStack icon(int slot, String kind, Disk in) {
        ItemStack is = device.inventory.get(slot);
        if (kind == null && (is == null || is.isEmpty())) {
            return new ItemBuilder(Material.GLASS_PANE).setName(lang.component("menu.drive.empty")).setLore(List.of(lang.component("menu.drive.empty_hint"))).build();
        }
        ItemMeta meta = is.getItemMeta(); // el inventario ya da una copia
        List<Component> lore = new ArrayList<>();
        if (in != null) {
            lore.addAll(tools.items().lore(in));
        } else if (kind != null) {
            lore.add(lang.component("item.disk.bytes", "used", "0", "bytes", UtilitiesItems.number(type.bytes(kind))));
        }
        lore.add(lang.component("menu.drive.take_hint"));
        if (in != null) lore.add(lang.component("menu.drive.pour_hint"));
        meta.lore(lore);
        is.setItemMeta(meta);
        return is;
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
        if (gone()) {
            return;
        }
        for (int i = 0; i < DISKS.length; i++) {
            if (DISKS[i] != event.getRawSlot()) continue;
            if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT) done(tools.clicks().take(player, device, i));
            else if ((event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) && type.kind(device, i) != null) {
                long moved = type.pour(device, i);
                if (moved > 0) lang.send(player, "menu.drive.poured", "count", UtilitiesItems.number(moved)); else lang.send(player, "menu.drive.poured_nothing");
                refreshEnergy();
            }
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        switch (event.getRawSlot()) {
            case FILTER -> {
                tools.filter().accept(this, this::reopen);
                return;
            }
            case PRIORITY -> StorePriority.cycle(device);
            case PICK -> {
                close();
                tools.pick().accept(player, device);
                return;
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main, this::reopen).open();
                }
                return;
            }
            default -> { return; }
        }
        build();
    }

    private void reopen() {
        new DriveMenu(player, device, lang, index, trust, main, access, tools).open();
    }

    /** Un clic en un disco de lo suyo lo pone. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType c = event.getClick();
        if (gone() || c != ClickType.LEFT && c != ClickType.RIGHT && c != ClickType.SHIFT_LEFT && c != ClickType.SHIFT_RIGHT) {
            return;
        }
        tools.clicks().put(player, device, event.getSlot(), this::done);
    }

    private void done(Did did) {
        tell(lang, player, did);
        if (com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(player) == this) refreshEnergy();
    }

    /** El sonido o el aviso de lo que pasó. */
    public static void tell(LangManager lang, Player p, Did did) {
        switch (did) {
            case PUT -> p.playSound(p, "minecraft:entity.item_frame.add_item", 0.5f, 1);
            case TOOK -> p.playSound(p, "minecraft:entity.item.pickup", 0.3f, 1);
            case NOTHING -> { }
            default -> lang.send(p, "menu.drive.why." + did.name().toLowerCase(Locale.ROOT));
        }
    }
}
