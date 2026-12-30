package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.store.MonitorType;
import com.sack.rpgroll.utilities.store.RangeType;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.index.FarChests.Seen;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.EndWork;
import com.sack.rpgroll.utilities.pipe.FluidRoutes;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import com.sack.rpgroll.utilities.order.ProcessorType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Las redes de una pieza: sus puentes y enlaces, los extremos de la de objetos, los depósitos de las de líquidos y sus válvulas, con lo que movió cada uno
 * en el último minuto y por qué está parado. Solo se mira.
 */
public final class NetMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "pipe_network";
    private static final int PAGE = 45;
    private static final int PREVIOUS = 45;
    private static final int INFO = 49;
    private static final int NEXT = 53;

    private final Device device;
    private final LangManager lang;
    private final Tools tools;
    private int page;

    /**
     * Lo que necesita de su plugin.
     *
     * @param grid    la red de objetos, con {@code work} y {@code stats}
     * @param liquids las de fluidos y experiencia
     * @param grids   las cuatro, para sus puentes y enlaces
     * @param icons   el ítem de un tipo de dispositivo, por su id
     * @param seen    cuántos cofres ve un indexador, una terminal o un monitor
     */
    public record Tools(DeviceGrid grid, EndWork work, PipeStats stats, List<FluidRoutes> liquids, Valves valves,
                        Function<String, ItemStack> icons, FluidIcons fluids, Collection<DeviceGrid> grids, Crossings crossings, Function<Device, Seen> seen) {}

    public NetMenu(Player player, Device device, LangManager lang, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.pipe_network.title")), 54);
        this.device = device;
        this.lang = lang;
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
        List<Supplier<ItemStack>> all = new ArrayList<>(); // solo se dibujan los de esta página
        List<Component> info = new ArrayList<>();
        Set<Device> crossings = Crossings.touching(tools.grids(), device.pos);
        crossings.forEach(d -> all.add(() -> piece(d, CrossingMenu.summary(lang, tools.crossings(), d))));
        Pipes.View net = Pipes.view(tools.grid(), device.pos);
        if (net != null) {
            net.ends().forEach(d -> all.add(() -> piece(d, List.of(EndMenu.whyLine(lang, d, tools.work()),
                    lang.component("menu.end.moved", "count", tools.stats().lastMinute(d))))));
            net.indexers().forEach(d -> all.add(() -> {
                Seen seen = tools.seen().apply(d);
                return piece(d, List.of(lang.component("menu.pipe_network.chests", "count", seen.loaded()),
                        lang.component("menu.pipe_network.far_chests", "count", seen.far())));
            }));
            net.ranges().forEach(d -> all.add(() -> piece(d, List.of(lang.component("menu.pipe_network.range", "blocks", ((RangeType) d.type).range())))));
            info.add(lang.component("menu.pipe_network.pipes", "count", net.pipes()));
            info.add(lang.component("menu.pipe_network.ends", "count", net.ends().size()));
            info.add(lang.component("menu.pipe_network.stores", "count", net.stores()));
            info.add(lang.component("menu.pipe_network.machines", "count", net.machines()));
            int terminals = (int) net.indexers().stream().filter(TerminalAccess::terminal).count();
            int monitors = (int) net.indexers().stream().filter(d -> d.type instanceof MonitorType).count();
            some(info, "drives", net.drives());
            some(info, "terminals", terminals);
            some(info, "monitors", monitors);
            some(info, "ranges", net.ranges().size());
            if (!net.processors().isEmpty()) {
                info.add(lang.component("menu.pipe_network.processors", "count", net.processors().size(),
                        "working", net.processors().stream().filter(ProcessorType::hasOrder).count()));
            }
        }
        Set<Device> valves = new LinkedHashSet<>();
        for (FluidRoutes r : tools.liquids()) {
            FluidRoutes.View v = r.view(device.pos);
            if (v == null) {
                continue;
            }
            v.tanks().forEach(h -> all.add(() -> tank(r, h)));
            valves.addAll(v.valves());
            info.add(lang.component("menu.pipe_network.liquid", "kind", lang.raw("pipe.kind." + r.carry().id()), "pieces", v.pieces(),
                    "tanks", v.tanks().size(), "valves", v.valves().size()));
        }
        valves.forEach(d -> all.add(() -> piece(d, List.of(lang.component("menu.valve.why." + tools.valves().why(d).id()),
                lang.component("menu.valve.moved", "amount", UtilitiesItems.number(tools.valves().lastMinute(d)))))));
        if (!crossings.isEmpty()) {
            info.add(lang.component("menu.pipe_network.crossings", "count", crossings.size()));
        }
        int pages = Math.max(1, (all.size() + PAGE - 1) / PAGE);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < PAGE && page * PAGE + i < all.size(); i++) {
            setItem(i, all.get(page * PAGE + i).get());
        }
        if (page > 0) {
            setItem(PREVIOUS, new ItemBuilder(Material.ARROW).setName(lang.component("menu.pipe_network.previous")).build());
        }
        if (page < pages - 1) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.pipe_network.next")).build());
        }
        setItem(INFO, new ItemBuilder(Material.BOOK).setName(lang.component("menu.pipe_network.info")).setLore(info).build());
    }

    /** Lo que casi ninguna red tiene, solo si está. */
    private void some(List<Component> info, String key, int n) {
        if (n > 0) {
            info.add(lang.component("menu.pipe_network." + key, "count", n));
        }
    }

    /** Lo que lleva dentro de lo que va por esa red, lo que dio y recibió y por qué. */
    private ItemStack tank(FluidRoutes r, FluidRoutes.Hanging h) {
        Device d = h.device();
        List<Component> lore = new ArrayList<>();
        for (int i = 0; i < d.fluids.size(); i++) {
            String f = d.fluids.fluid(i);
            if (f != null && Experience.FLUID.equals(f) == (r.carry() == Carry.EXPERIENCE)) {
                lore.add(tools.fluids().contents(d.fluids, i));
            }
        }
        lore.add(lang.component("menu.pipe_network.flow", "given", UtilitiesItems.number(r.given(d)),
                "received", UtilitiesItems.number(r.received(d))));
        lore.add(lang.component("menu.pipe_network.why." + h.why().id()));
        return piece(d, lore);
    }

    private ItemStack piece(Device d, List<Component> lines) {
        ItemStack icon = tools.icons().apply(d.type.id());
        if (icon == null) {
            return new ItemBuilder(Material.HOPPER).setName(lang.component("menu.pipe_network.end", "type", d.type.id())).build();
        }
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(lang.component("menu.pipe_network.end", "type", UtilitiesItems.typeName(lang, d.type.id())));
        List<Component> lore = new ArrayList<>(lines);
        lore.add(lang.component("menu.pipe_network.at", "x", d.pos.x(), "y", d.pos.y(), "z", d.pos.z()));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    @Override
    public void refreshEnergy() {
        build();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        if (event.getRawSlot() == PREVIOUS) {
            page--;
        } else if (event.getRawSlot() == NEXT) {
            page++;
        } else {
            return;
        }
        build();
    }
}
