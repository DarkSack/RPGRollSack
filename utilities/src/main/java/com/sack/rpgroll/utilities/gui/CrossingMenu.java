package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.machine.Filter.Mark;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.Redstone;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** El menú de un puente o de un extremo que envía: qué pasa, con qué señal, hacia dónde y a quién. */
public final class CrossingMenu extends InventoryGUI implements DeviceGui {
    /** El primero de los cuatro botones; van de dos en dos. */
    private static final int CARRY = 1;
    private static final int MARKS = 9;
    private static final int MODE = 18;
    private static final int REDSTONE = 20;
    private static final int TURN = 24;
    private static final int RECEIVERS = 26;
    private static final int STATE = 27;
    private static final int OWNER = 29;
    private static final int INFO = 31;
    private static final int ACCESS = 35;

    /**
     * Lo que necesitan los menús de enlaces de su plugin.
     *
     * @param relink    rehace en las redes lo de uno que cambió de receptores o de modo
     * @param receivers los receptores que puede elegir, y los que ya tiene, de la base
     * @param types     el tipo de un id
     * @param open      abre el menú que le toca a un dispositivo
     */
    public record Tools(Crossings crossings, Links links, Supplier<RecipeItems> items, Stacks stacks, Consumer<Device> relink,
                        Function<Device, CompletableFuture<List<DeviceRow>>> receivers, Function<String, Optional<DeviceType>> types,
                        BiConsumer<Player, Device> open) {}

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Tools tools;

    /** @param device un puente o un extremo que envía */
    public CrossingMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(device.type instanceof BridgeType ? "crossing_bridge" : "crossing_link",
                lang.component("menu.machine.title", "type", UtilitiesItems.typeName(lang, device.type.id()))), 36);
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
        for (Carry c : Carry.values()) {
            setItem(CARRY + 2 * c.ordinal(), new ItemBuilder(icon(c)).setName(lang.component("menu.crossing.carry", "kind",
                    lang.raw("pipe.kind." + c.id()), "mode", lang.raw(Crossing.carries(device, c) ? "menu.crossing.on" : "menu.crossing.off")))
                    .setLore(List.of(lang.component("menu.filter.mode_hint"))).build());
        }
        List<Mark> marks = Filter.marks(device, Filter.BASIC);
        for (int i = 0; i < marks.size(); i++) {
            setItem(MARKS + i, marks.get(i) == null ? tools.stacks().air()
                    : Samples.icon(marks.get(i).sample(), tools.items().get(), tools.stacks()));
        }
        boolean except = Filter.except(device);
        setItem(MODE, new ItemBuilder(except ? Material.BARRIER : Material.HOPPER)
                .setName(lang.component(except ? "menu.end.except" : "menu.end.only"))
                .setLore(List.of(lang.component("menu.end.marks_hint"), lang.component("menu.filter.mode_hint"))).build());
        setItem(REDSTONE, MachineMenu.redstoneItem(lang, device));
        if (device.type instanceof BridgeType) {
            setItem(TURN, new ItemBuilder(Material.COMPASS).setName(lang.component("menu.machine.front", "face",
                    lang.raw("face." + FacesMenu.NAMES.get(Front.face(device))))).setLore(List.of(lang.component("menu.crossing.front_hint"))).build());
        } else {
            if (twoWay(device)) {
                setItem(TURN, side(lang, device));
            }
            setItem(RECEIVERS, new ItemBuilder(Material.ENDER_EYE).setName(lang.component("menu.crossing.receivers",
                    "count", Links.of(device).size(), "max", Links.MAX))
                    .setLore(List.of(lang.component("menu.crossing.running", "count", tools.links().receivers(device).size()),
                            lang.component(AccessMenu.canChange(player, device) ? "menu.crossing.receivers_hint" : "menu.crossing.only_owner"))).build());
        }
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        state();
    }

    private static Material icon(Carry c) {
        return switch (c) {
            case ITEM -> Material.CHEST;
            case FLUID -> Material.WATER_BUCKET;
            case EXPERIENCE -> Material.EXPERIENCE_BOTTLE;
            case ENERGY -> Material.REDSTONE;
        };
    }

    static boolean twoWay(Device d) {
        return d.type instanceof LinkType t && t.role() == LinkType.Role.BOTH;
    }

    /** El botón de enviar o recibir de un conector. */
    static ItemStack side(LangManager lang, Device d) {
        boolean sends = ((LinkType) d.type).sends(d);
        return new ItemBuilder(sends ? Material.ENDER_PEARL : Material.HOPPER).setName(lang.component("menu.crossing.side", "mode",
                lang.raw(sends ? "menu.crossing.send" : "menu.crossing.receive"))).setLore(List.of(lang.component("menu.crossing.side_hint"))).build();
    }

    /** Lo que pasó de cada clase en el último minuto. */
    static List<Component> moved(LangManager lang, Crossings crossings, Device d) {
        List<Component> out = new ArrayList<>();
        for (Carry c : Carry.values()) {
            out.add(lang.component("menu.crossing.moved", "kind", lang.raw("pipe.kind." + c.id()), "amount",
                    UtilitiesItems.number(crossings.lastMinute(d, c))));
        }
        return out;
    }

    /** Para el medidor: cómo está, a cuántos envía o cuántos le envían, sin decir dónde están, y lo que pasó. */
    static List<Component> summary(LangManager lang, Crossings crossings, Device d) {
        List<Component> out = new ArrayList<>();
        if (d.type instanceof LinkType t && t.receives(d)) {
            out.add(lang.component("menu.receiver.senders", "count", crossings.senders(d).size()));
        } else {
            out.add(lang.component("menu.crossing.why." + crossings.why(d).id()));
            if (d.type instanceof LinkType) {
                out.add(lang.component("menu.crossing.receivers", "count", Links.of(d).size(), "max", Links.MAX));
            }
        }
        out.addAll(moved(lang, crossings, d));
        return out;
    }

    private void state() {
        setItem(STATE, new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.crossing.why." + tools.crossings().why(device).id()))
                .setLore(moved(lang, tools.crossings(), device)).build());
    }

    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            state();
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
        if (gone()) {
            return;
        }
        boolean left = event.getClick() == ClickType.LEFT;
        if (!left && event.getClick() != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        boolean bridge = device.type instanceof BridgeType;
        if (raw >= MARKS && raw < MARKS + Filter.BASIC) {
            if (!Filter.mark(device, raw - MARKS, event.getCursor(), tools.items().get(), tools.stacks())) {
                lang.send(player, "menu.filter.full");
            }
        } else if (raw >= CARRY && raw < MARKS && (raw - CARRY) % 2 == 0) {
            Crossing.toggle(device, Carry.values()[(raw - CARRY) / 2]);
        } else if (raw == MODE) {
            Filter.toggle(device);
        } else if (raw == REDSTONE) {
            Redstone.cycle(device);
        } else if (raw == TURN && bridge) {
            Front.turn(device, left ? 1 : -1);
        } else if (raw == TURN && twoWay(device)) {
            LinkType.flip(device);
            tools.relink().accept(device);
            tools.open().accept(player, device);
            return;
        } else if (raw == RECEIVERS && !bridge && AccessMenu.canChange(player, device)) {
            list();
            return;
        } else if (raw == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main, () -> tools.open().accept(player, device)).open();
            return;
        } else {
            return;
        }
        build();
    }

    private void list() {
        tools.receivers().apply(device).whenCompleteAsync((rows, ex) -> {
            if (ex != null) {
                lang.send(player, "menu.receivers.failed");
            } else if (!gone() && AccessMenu.canChange(player, device)) {
                new ReceiversMenu(player, device, lang, index, access, tools, rows).open();
            }
        }, main);
    }

    /** Para coger de lo suyo lo que va a marcar. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        SlotClicks.own(event);
    }
}
