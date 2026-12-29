package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.StorePriority;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** El menú de un cajón o un barril: lo que guarda, si es de eso para siempre, si tira lo que sobra y recogerlo. */
public final class DrawerMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "drawer";
    /** Lo que guarda, solo para verlo: se mete y se saca por el frente. */
    static final int FIRST = 1;
    static final int LOCK = 10;
    static final int VOID = 12;
    static final int PRIORITY = 14;
    static final int PICK = 16;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    static final int ACCESS = 26;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Stacks stacks;
    private final BiConsumer<Player, Device> pick;

    /** @param pick lo rompe si quien lo pide puede, y si no, se lo dice */
    public DrawerMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Stacks stacks, BiConsumer<Player, Device> pick) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.stacks = stacks;
        this.pick = pick;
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
        boolean locked = DrawerType.locked(device);
        setItem(LOCK, button(locked ? Material.IRON_BARS : Material.IRON_TRAPDOOR, locked ? "locked" : "unlocked"));
        boolean voids = DrawerType.voids(device);
        setItem(VOID, button(voids ? Material.LAVA_BUCKET : Material.BUCKET, voids ? "voids" : "keeps"));
        setItem(PRIORITY, priorityItem(lang, StorePriority.of(device)));
        setItem(PICK, button(Material.CHEST_MINECART, "pick"));
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
    }

    private ItemStack button(Material icon, String key) {
        return new ItemBuilder(icon).setName(lang.component("menu.drawer." + key))
                .setLore(List.of(lang.component("menu.drawer." + key + "_hint"))).build();
    }

    static ItemStack priorityItem(LangManager lang, Priority p) {
        return new ItemBuilder(p == Priority.HIGH ? Material.GOLD_INGOT : p == Priority.NORMAL ? Material.IRON_INGOT : Material.COPPER_INGOT)
                .setName(lang.component("menu.end.priority", "priority", lang.raw("menu.end.priority_" + p.name().toLowerCase(Locale.ROOT))))
                .setLore(List.of(lang.component("menu.drawer.priority_hint"), lang.component("menu.filter.mode_hint"))).build();
    }

    /** Lo que guarda, al día. */
    @Override
    public void refreshEnergy() {
        if (device.busy) {
            return;
        }
        DrawerType type = (DrawerType) device.type;
        for (int i = 0; i < type.slots(device); i++) {
            ItemStack icon = type.item(device, i);
            Component amount = lang.component("menu.drawer.amount", "count", UtilitiesItems.number(type.amount(device, i)),
                    "max", UtilitiesItems.number(type.capacity(device, i)));
            if (stacks.empty(icon)) {
                icon = new ItemBuilder(Material.GLASS_PANE).setName(lang.component("menu.drawer.empty")).setLore(List.of(amount)).build();
            } else {
                ItemMeta meta = icon.getItemMeta();
                meta.lore(List.of(amount));
                icon.setItemMeta(meta);
            }
            setItem(FIRST + i * 2, icon);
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
        if (gone() || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        switch (event.getRawSlot()) {
            case LOCK -> DrawerType.toggleLocked(device);
            case VOID -> DrawerType.toggleVoids(device);
            case PRIORITY -> StorePriority.cycle(device);
            case PICK -> {
                close();
                pick.accept(player, device);
                return;
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main,
                            () -> new DrawerMenu(player, device, lang, index, trust, main, access, stacks, pick).open()).open();
                }
                return;
            }
            default -> { return; }
        }
        build();
    }
}
