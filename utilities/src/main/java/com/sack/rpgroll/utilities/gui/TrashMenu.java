package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.TrashLog;
import com.sack.rpgroll.utilities.store.TrashType;
import com.sack.rpgroll.utilities.store.TrashType.Of;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/** El menú de una papelera: qué borra por la red y, la de objetos, lo que se mete a mano y el botón que lo borra. */
public final class TrashMenu extends InventoryGUI implements DeviceGui {
    static final int MARKS = 27;
    static final int ERASE = 40;
    /** En la de fluidos, qué borra; en la de energía, si gasta. */
    static final int CHOICE = 13;

    /** Lo que necesita de su plugin. */
    public record Tools(Stacks stacks, PlayerSaves saves, Supplier<RecipeItems> items, FluidIcons fluids, TrashLog log) {}

    private final Device device;
    private final TrashType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Tools tools;
    private final FreeSlots slots;

    /** @param device uno de tipo {@link TrashType} */
    public TrashMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(items(device) ? "trash_item" : "trash", lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), items(device) ? 45 : 27);
        this.device = device;
        this.type = (TrashType) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.tools = tools;
        this.slots = items(device) ? new FreeSlots(player, device, tools.stacks(), tools.saves(), TrashType.SLOTS, this::show) : null;
    }

    private static boolean items(Device d) {
        return ((TrashType) d.type).of() == Of.ITEM;
    }

    @Override
    public Device device() {
        return device;
    }

    private int last() {
        return inventory.getSize() - 9;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = slots == null ? 0 : TrashType.SLOTS; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        switch (type.of()) {
            case ITEM -> {
                refreshEnergy();
                List<Filter.Mark> marks = Filter.marks(device, Filter.BASIC);
                for (int i = 0; i < marks.size(); i++) {
                    setItem(MARKS + i, marks.get(i) == null ? null : Samples.icon(marks.get(i).sample(), tools.items().get(), tools.stacks()));
                }
                setItem(ERASE, button(Material.LAVA_BUCKET, "erase"));
            }
            case FLUID -> setItem(CHOICE, type.fluid(device) == null ? button(Material.BUCKET, "no_fluid")
                    : tools.fluids().choice("menu.trash.fluid", type.fluid(device)));
            case ENERGY -> setItem(CHOICE, TrashType.burns(device) ? button(Material.REDSTONE_TORCH, "on") : button(Material.LEVER, "off"));
        }
        setItem(last(), DeviceMenu.ownerItem(lang, device));
        setItem(last() + 2, button(Material.BOOK, "info"));
        if (AccessMenu.canChange(player, device)) {
            setItem(last() + 8, AccessMenu.button(lang, device));
        }
    }

    private ItemStack button(Material icon, String key) {
        return new ItemBuilder(icon).setName(lang.component("menu.trash." + key)).setLore(List.of(lang.component("menu.trash." + key + "_hint"))).build();
    }

    private void show(int i) {
        setItem(i, slots.draw(i));
    }

    /** Lo que otro jugador haya metido o borrado. */
    @Override
    public void refreshEnergy() {
        for (int i = 0; slots != null && !device.busy && i < TrashType.SLOTS; i++) {
            show(i);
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

    private void changed() {
        type.changed(device);
        refreshEnergy();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone()) {
            return;
        }
        int raw = event.getRawSlot();
        if (slots != null && raw >= 0 && raw < TrashType.SLOTS) {
            if (slots.click(event, raw)) {
                changed();
            }
            return;
        }
        boolean left = event.getClick() == ClickType.LEFT;
        if (!left && event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (raw == last() + 8 && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main,
                    () -> new TrashMenu(player, device, lang, index, trust, main, access, tools).open()).open();
            return;
        }
        if (slots == null && raw == CHOICE) {
            if (type.of() == Of.FLUID) {
                type.nextFluid(device, left ? 1 : -1);
            } else {
                TrashType.toggle(device);
            }
        } else if (slots != null && raw >= MARKS && raw < MARKS + Filter.BASIC) {
            if (!Filter.mark(device, raw - MARKS, event.getCursor(), tools.items().get(), tools.stacks())) {
                lang.send(player, "menu.filter.full");
            }
        } else if (slots != null && raw == ERASE) {
            erase();
        } else {
            return;
        }
        build();
    }

    private void erase() {
        Map<String, Integer> all = new TreeMap<>();
        for (int i = 0; i < TrashType.SLOTS; i++) {
            ItemStack s = device.inventory.get(i);
            if (!tools.stacks().empty(s)) {
                all.merge(tools.log().name(tools.stacks().withAmount(s, 1)), s.getAmount(), Integer::sum);
                device.inventory.set(i, null);
            }
        }
        if (!all.isEmpty()) {
            tools.log().erased(player.getName(), device, all);
            changed();
        }
    }

    @Override
    public void handleDrag(InventoryDragEvent event) {
        if (slots != null && !gone() && slots.drag(event, inventory.getSize())) {
            changed();
        }
    }

    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && slots != null && !gone() && slots.shift(event)) {
            changed();
        }
    }
}
