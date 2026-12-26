package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.machine.Filter.Mark;
import com.sack.rpgroll.utilities.machine.Filter.Part;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.pipe.EndWork;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.pipe.PipeStats;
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
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * El menú del extractor, del insertador y del nodo: qué pasa, cómo reparte o con qué prioridad recibe, cuándo trabaja y
 * hacia dónde mira. Con la tarjeta, 27 marcas y, al elegir una con clic derecho, su cantidad y lo que mira de ella.
 */
public final class EndMenu extends InventoryGUI implements DeviceGui {
    /** Lo de la marca elegida va en la fila de arriba. */
    private static final int CHOSEN = 0;
    private static final int FIRST_PART = 2;
    private static final int AMOUNT = 6;
    private static final int MARKS = 9;
    private static final int MODE = 36;
    private static final int SPREAD = 38;
    private static final int PRIORITY = 39;
    private static final int CARD = 41;
    private static final int REDSTONE = 43;
    private static final int FRONT = 44;
    private static final int STATE = 45;
    private static final int OWNER = 47;
    private static final int INFO = 49;
    private static final int ACCESS = 53;

    /** Lo que necesita de su plugin. */
    public record Tools(EndWork work, PipeStats stats, Supplier<RecipeItems> items, Stacks stacks) {}

    private final Device device;
    private final EndType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Tools tools;
    /** La marca elegida, o -1. */
    private int chosen = -1;

    /** @param device uno de tipo {@link EndType} */
    public EndMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(background((EndType) device.type), lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.type = (EndType) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.tools = tools;
    }

    /** El fondo según lo que hace, no según su id: un bloque propio de blocks/ usa el de su tipo. */
    static String background(EndType t) {
        return !t.puts() ? "end_extractor" : !t.takes() ? "end_inserter" : "end_node";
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
        boolean advanced = type.advanced(device);
        List<Mark> marks = Filter.marks(device, advanced ? Filter.ADVANCED : Filter.BASIC);
        if (!advanced || chosen >= 0 && marks.get(chosen) == null) {
            chosen = -1;
        }
        for (int i = 0; i < marks.size(); i++) {
            setItem(MARKS + i, icon(marks.get(i), advanced));
        }
        if (chosen >= 0) {
            chosen(marks.get(chosen));
        } else {
            setItem(CHOSEN, new ItemBuilder(Material.SPYGLASS).setName(lang.component("menu.end.no_mark"))
                    .setLore(List.of(lang.component(advanced ? "menu.end.choose_hint" : "menu.end.no_mark_card"))).build());
        }
        boolean except = Filter.except(device);
        List<Component> hints = new ArrayList<>(List.of(lang.component("menu.end.marks_hint"), lang.component("menu.filter.mode_hint")));
        if (advanced) {
            hints.add(lang.component("menu.end.choose_hint"));
        }
        setItem(MODE, new ItemBuilder(except ? Material.BARRIER : Material.HOPPER)
                .setName(lang.component(except ? "menu.end.except" : "menu.end.only")).setLore(hints).build());
        if (type.takes()) {
            String how = EndWork.balanced(device) ? "balanced" : "turns";
            setItem(SPREAD, new ItemBuilder(EndWork.balanced(device) ? Material.HEAVY_WEIGHTED_PRESSURE_PLATE : Material.CLOCK)
                    .setName(lang.component("menu.end." + how)).setLore(List.of(lang.component("menu.end." + how + "_hint"),
                            lang.component("menu.filter.mode_hint"))).build());
        }
        if (type.puts()) {
            Priority p = EndWork.priority(device);
            setItem(PRIORITY, new ItemBuilder(switch (p) {
                case HIGH -> Material.GOLD_INGOT;
                case NORMAL -> Material.IRON_INGOT;
                case LOW -> Material.COPPER_INGOT;
            }).setName(lang.component("menu.end.priority", "priority", lang.raw("menu.end.priority_" + p.name().toLowerCase(Locale.ROOT))))
                    .setLore(List.of(lang.component("menu.end.priority_hint"), lang.component("menu.filter.mode_hint"))).build());
        }
        setItem(CARD, advanced ? device.inventory.get(EndType.CARD) : new ItemBuilder(Material.PAPER)
                .setName(lang.component("menu.end.card")).setLore(List.of(lang.component("menu.end.card_hint"))).build());
        setItem(REDSTONE, MachineMenu.redstoneItem(lang, device));
        setItem(FRONT, new ItemBuilder(Material.COMPASS).setName(lang.component("menu.machine.front", "face",
                lang.raw("face." + FacesMenu.NAMES.get(Front.face(device))))).setLore(List.of(lang.component("menu.end.front_hint"))).build());
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        state();
    }

    /** Una marca con opciones las cuenta en su descripción. */
    private ItemStack icon(Mark m, boolean advanced) {
        if (m == null) {
            return tools.stacks().air();
        }
        ItemStack icon = Samples.icon(m.sample(), tools.items().get(), tools.stacks());
        if (tools.stacks().empty(icon) || !advanced || m.amount() == 0 && m.ignored().isEmpty()) {
            return icon;
        }
        List<Component> lore = new ArrayList<>();
        if (m.amount() > 0) {
            lore.add(amount(m));
        }
        m.ignored().forEach(p -> lore.add(part(p, true)));
        ItemMeta meta = icon.getItemMeta();
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private Component part(Part p, boolean ignored) {
        return lang.component("menu.end.part_" + p.name().toLowerCase(Locale.ROOT),
                "mode", lang.raw(ignored ? "menu.end.ignored" : "menu.end.checked"));
    }

    private Component amount(Mark m) {
        return m.amount() == 0 ? lang.component("menu.end.amount_none")
                : lang.component("menu.end.amount_" + (!type.puts() ? "keep" : !type.takes() ? "limit" : "both"), "number", m.amount());
    }

    private void chosen(Mark m) {
        setItem(CHOSEN, icon(m, true));
        for (Part p : Part.values()) {
            setItem(FIRST_PART + p.ordinal(), new ItemBuilder(switch (p) {
                case NAME -> Material.NAME_TAG;
                case ENCHANTMENTS -> Material.ENCHANTED_BOOK;
                case WEAR -> Material.ANVIL;
            }).setName(part(p, m.ignored().contains(p))).setLore(List.of(lang.component("menu.filter.mode_hint"))).build());
        }
        setItem(AMOUNT, new ItemBuilder(Material.CHEST).setName(amount(m))
                .setLore(List.of(lang.component("menu.end.amount_hint"), lang.component("menu.end.amount_fast"))).build());
    }

    /** Por qué está como está. */
    static Component whyLine(LangManager lang, Device d, EndWork work) {
        EndWork.Why why = work.why(d);
        boolean inserter = !((EndType) d.type).takes();
        return lang.component("menu.end.why." + (inserter && why == EndWork.Why.WORKING ? "ready"
                : inserter && why == EndWork.Why.FULL ? "chest_full" : why.id()));
    }

    private void state() {
        setItem(STATE, new ItemBuilder(Material.COMPARATOR).setName(whyLine(lang, device, tools.work()))
                .setLore(List.of(lang.component("menu.end.moved", "count", tools.stats().lastMinute(device)))).build());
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
        int raw = event.getRawSlot();
        if (raw == CARD) {
            SlotClicks.device(event, player, device, EndType.CARD);
            build();
            return;
        }
        if (raw == AMOUNT && chosen >= 0) {
            int step = switch (event.getClick()) {
                case LEFT -> 1;
                case RIGHT -> -1;
                case SHIFT_LEFT -> 64;
                case SHIFT_RIGHT -> -64;
                default -> 0;
            };
            Filter.amount(device, chosen, Filter.marks(device, Filter.ADVANCED).get(chosen).amount() + step);
            build();
            return;
        }
        boolean left = event.getClick() == ClickType.LEFT;
        if (!left && event.getClick() != ClickType.RIGHT) {
            return;
        }
        int mark = raw - MARKS;
        if (mark >= 0 && mark < (type.advanced(device) ? Filter.ADVANCED : Filter.BASIC)) {
            mark(mark, left, event.getCursor());
        } else if (raw >= FIRST_PART && raw < FIRST_PART + Part.values().length && chosen >= 0) {
            Filter.toggle(device, chosen, Part.values()[raw - FIRST_PART]);
        } else if (raw == MODE) {
            Filter.toggle(device);
        } else if (raw == SPREAD && type.takes()) {
            EndWork.toggleBalanced(device);
        } else if (raw == PRIORITY && type.puts()) {
            EndWork.cyclePriority(device);
        } else if (raw == REDSTONE) {
            Redstone.cycle(device);
        } else if (raw == FRONT) {
            Front.turn(device, left ? 1 : -1);
        } else if (raw == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main,
                    () -> new EndMenu(player, device, lang, index, trust, main, access, tools).open()).open();
            return;
        } else {
            return;
        }
        build();
    }

    /** Con un ítem en el cursor, lo marca; sin él, el clic derecho elige la marca (con la tarjeta) y el izquierdo la borra. */
    private void mark(int i, boolean left, ItemStack cursor) {
        if (tools.stacks().empty(cursor) && !left && type.advanced(device)) {
            chosen = chosen == i ? -1 : i;
        } else if (!Filter.mark(device, i, cursor, tools.items().get(), tools.stacks())) {
            lang.send(player, "menu.filter.full");
        }
    }

    /** Para coger de lo suyo lo que va a marcar; con Mayús, la tarjeta va a su sitio. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && !gone() && SlotClicks.player(event, device)) {
            build();
        }
    }
}
