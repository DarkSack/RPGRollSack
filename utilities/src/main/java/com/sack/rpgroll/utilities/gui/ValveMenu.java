package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.pipe.ValveType;
import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.world.Redstone;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;

/** El menú de una válvula: abrirla, con qué señal, qué líquido cruza y cuánto. */
public final class ValveMenu extends InventoryGUI implements DeviceGui {
    private static final int REDSTONE = 10;
    private static final int OPEN = 13;
    private static final int FLUID = 15;
    private static final int LIMIT = 16;
    private static final int STATE = 18;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    private static final int ACCESS = 26;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final FluidIcons fluids;
    private final Valves valves;

    /** @param device uno de tipo {@link ValveType} */
    public ValveMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, FluidIcons fluids, Valves valves) {
        super(player, MenuSkin.get(MainMenu.MODULE).title("valve", lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.fluids = fluids;
        this.valves = valves;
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
        boolean closed = ValveType.closed(device);
        List<Component> lore = new ArrayList<>(List.of(lang.component("menu.valve.click")));
        if (ValveType.cuts(device, index)) {
            lore.add(lang.component("menu.valve.cuts"));
        }
        setItem(OPEN, new ItemBuilder(closed ? Material.RED_CONCRETE : Material.LIME_CONCRETE)
                .setName(lang.component(closed ? "menu.valve.closed" : "menu.valve.open")).setLore(lore).build());
        setItem(REDSTONE, MachineMenu.redstoneItem(lang, device));
        setItem(FLUID, fluids.choice("menu.valve.fluid", device.data(ValveType.FLUID)));
        long limit = ValveType.limit(device);
        setItem(LIMIT, new ItemBuilder(Material.CLOCK).setName(limit == 0 ? lang.component("menu.valve.no_limit")
                : lang.component("menu.valve.limit", "number", UtilitiesItems.number(limit)))
                .setLore(List.of(lang.component("menu.valve.limit_hint"))).build());
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        state();
    }

    private void state() {
        setItem(STATE, new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.valve.why." + valves.why(device).id()))
                .setLore(List.of(lang.component("menu.valve.moved", "amount", UtilitiesItems.number(valves.lastMinute(device))))).build());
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
        int step = event.getClick() == ClickType.LEFT ? 1 : -1;
        switch (event.getRawSlot()) {
            case OPEN -> ValveType.toggle(device);
            case REDSTONE -> Redstone.cycle(device);
            case FLUID -> device.data(ValveType.FLUID, fluids.fluids().get().next(device.data(ValveType.FLUID), step));
            case LIMIT -> ValveType.cycleLimit(device, step);
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main,
                            () -> new ValveMenu(player, device, lang, index, trust, main, access, fluids, valves).open()).open();
                }
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }
}
