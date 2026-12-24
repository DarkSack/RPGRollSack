package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.machine.SorterType;
import com.sack.rpgroll.utilities.machine.ItemMachineType;
import com.sack.rpgroll.utilities.machine.CraftWork;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.machine.MachineJob;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.WorkMachine;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.ItemCollector;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.ZoneType;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * El menú de una máquina de recetas: entradas, progreso, salidas y mejoras. Como en {@link DeviceMenu}, ningún clic
 * vanilla llega a las ranuras.
 */
public final class MachineMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "machine";

    /** La casilla de cada ranura del dispositivo, por su número: 6 entradas, 6 salidas, 4 mejoras y los 2 cubos. */
    private static final int[] SLOTS = {10, 11, 12, 19, 20, 21, 14, 15, 16, 23, 24, 25, 37, 38, 39, 40, 42, 43};
    /** La casilla de cada depósito: dos de entrada y dos de salida. */
    private static final int[] TANKS = {28, 29, 33, 34};
    private static final int PROGRESS = 22;
    /** Lo que se marca en un fabricador, un clasificador o un recolector. */
    private static final int SETTINGS = 31;
    private static final int STATE = 45;
    private static final int OWNER = 47;
    private static final int FRONT = 48;
    private static final int INFO = 49;
    private static final int REDSTONE = 50;
    private static final int FACES = 51;
    private static final int ACCESS = 53;

    private final Device device;
    private final WorkMachine type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Function<String, ItemStack> icon;
    private final FluidIcons fluids;

    /**
     * @param device uno de tipo {@link WorkMachine}
     * @param icon   un ítem nuevo de un tipo de dispositivo, o null si ya no existe; para las caras
     */
    public MachineMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access, Function<String, ItemStack> icon, FluidIcons fluids) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(((WorkMachine) device.type).menu(), lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.type = (WorkMachine) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.icon = icon;
        this.fluids = fluids;
    }

    @Override
    public Device device() {
        return device;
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

    /** Falso en las entradas, salidas y cubos que esta máquina no usa (escondidos si tienen algo). */
    private boolean used(int slot) {
        if (slot >= MachineType.BUCKET_IN) {
            return type.wet();
        }
        return slot >= MachineType.UPGRADE || slot < type.inputSlots()
                || slot >= MachineType.OUTPUT && slot < MachineType.OUTPUT + type.outputSlots();
    }

    /** La ranura del dispositivo que se ve en esa casilla, o -1. */
    private int deviceSlot(int raw) {
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] == raw && used(i)) {
                return i;
            }
        }
        return -1;
    }

    /** El depósito que se ve en esa casilla, o -1. */
    private int tank(int raw) {
        for (int i = 0; i < TANKS.length; i++) {
            if (TANKS[i] == raw && device.fluids.capacity(i) > 0) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        // Con fondo dibujado, todo esto va visible sobre un hueco: enseña datos que cambian
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(FACES, new ItemBuilder(Material.HOPPER).setName(lang.component("menu.machine.faces"))
                .setLore(List.of(lang.component("menu.machine.faces_hint"))).build());
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        repaint();
    }

    /** Lo que cambia mientras trabaja. */
    private void repaint() {
        for (int i = 0; i < SLOTS.length; i++) {
            if (used(i)) {
                setItem(SLOTS[i], device.inventory.get(i));
            }
        }
        for (int i = 0; i < TANKS.length; i++) {
            if (device.fluids.capacity(i) > 0) {
                setItem(TANKS[i], fluids.tank(device, i));
            }
        }
        setItem(PROGRESS, progressItem());
        ItemStack settings = settingsItem();
        if (settings != null) {
            setItem(SETTINGS, settings);
        }
        if (type.front()) {
            setItem(FRONT, new ItemBuilder(Material.COMPASS).setName(lang.component("menu.machine.front", "face",
                    lang.raw("face." + FacesMenu.NAMES.get(Front.face(device))))).setLore(List.of(lang.component("menu.machine.front_hint"))).build());
        }
        if (type.redstone()) {
            setItem(REDSTONE, redstoneItem(lang, device));
        }
        setItem(STATE, DeviceMenu.stateItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
    }

    /** El patrón del fabricador; null en las que no se marca nada. */
    private CraftWork crafter() {
        return type instanceof ItemMachineType t && t.work() instanceof CraftWork c ? c : null;
    }

    /** El filtro del recolector de objetos; null en las demás. */
    private ItemCollector collector() {
        return type instanceof ZoneType t && t.work() instanceof ItemCollector c ? c : null;
    }

    private ItemStack settingsItem() {
        if (collector() != null) {
            return new ItemBuilder(Material.HOPPER).setName(lang.component("menu.filter.title"))
                    .setLore(List.of(lang.component("menu.filter.open"))).build();
        }
        if (type instanceof SorterType) {
            return new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.sorter.title"))
                    .setLore(List.of(lang.component("menu.sorter.open"))).build();
        }
        return crafter() == null ? null : new ItemBuilder(Material.CRAFTING_TABLE).setName(lang.component("menu.pattern.title"))
                .setLore(List.of(crafter().result(device).map(r -> lang.component("menu.pattern.makes", "item",
                        TableMenu.name(fluids.stacks(), r.output(), ""))).orElseGet(() -> lang.component("menu.pattern.nothing")),
                        lang.component("menu.pattern.open"))).build();
    }

    static ItemStack redstoneItem(LangManager lang, Device device) {
        Redstone mode = Redstone.of(device);
        return new ItemBuilder(switch (mode) {
            case ALWAYS -> Material.REDSTONE;
            case POWERED -> Material.REDSTONE_TORCH;
            case UNPOWERED -> Material.LEVER;
        }).setName(lang.component("menu.machine.redstone", "mode", lang.raw("redstone." + mode.id())))
                .setLore(List.of(lang.component("menu.machine.redstone_hint"))).build();
    }

    private ItemStack progressItem() {
        MachineJob job = MachineType.job(device);
        Component stopped = device.state == DeviceState.PROCESSING ? null
                : lang.component("menu.machine.stopped", "state", lang.raw("state." + device.state.name()));
        List<Component> lore = new ArrayList<>();
        if (job != null) {
            lore.add(lang.component("menu.machine.operations", "count", job.operations()));
            lore.add(lang.component("menu.machine.power", "energy", UtilitiesItems.number(job.perTick())));
            if (stopped != null) {
                lore.add(stopped);
            }
        }
        if (type.canPick(device)) {
            Component pick = type.picked(device, fluids::output);
            lore.add(lang.component("menu.machine.pick", "recipe",
                    pick == null ? lang.component("menu.machine.pick_auto") : pick));
            lore.add(lang.component("menu.machine.pick_hint"));
        }
        ItemBuilder clock = new ItemBuilder(Material.CLOCK).setName(job == null && stopped != null ? stopped
                : lang.component("menu.machine.progress", "percent", job == null ? 0 : (int) (100L * job.progress() / job.duration())));
        return (lore.isEmpty() ? clock : clock.setLore(lore)).build();
    }

    /** La energía, las ranuras, el progreso y el estado: la máquina los cambia sola con el menú abierto. */
    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            repaint();
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true); // nunca pasa el clic vanilla
        if (gone()) {
            return;
        }
        int raw = event.getRawSlot();
        int slot = deviceSlot(raw);
        if (slot >= 0) {
            ItemStack cursor = event.getCursor();
            boolean output = slot >= MachineType.OUTPUT && slot < MachineType.UPGRADE || slot == MachineType.BUCKET_OUT;
            if (!output || cursor == null || cursor.isEmpty()) { // de la salida solo se retira
                SlotClicks.device(event, player, device, slot);
                repaint();
            }
            return;
        }
        int tank = tank(raw);
        if (tank >= 0) {
            if (fluids.click(event, player, device, tank)) {
                repaint();
            }
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) { // isLeftClick incluye el doble clic
            return;
        }
        if (raw == PROGRESS) {
            type.pick(device, event.getClick() == ClickType.LEFT ? 1 : -1);
            repaint();
            return;
        }
        if (raw == FRONT && type.front()) {
            Front.turn(device, event.getClick() == ClickType.LEFT ? 1 : -1);
            repaint();
            return;
        }
        if (raw == REDSTONE && type.redstone()) {
            Redstone.cycle(device);
            repaint();
            return;
        }
        Runnable back = () -> new MachineMenu(player, device, lang, index, trust, main, access, icon, fluids).open();
        if (raw == SETTINGS && type instanceof SorterType) {
            new SorterMenu(player, device, lang, index, access, icon, fluids.items(), fluids.stacks()).open();
        } else if (raw == SETTINGS && crafter() != null) {
            new PatternMenu(player, device, crafter(), lang, index, access, fluids.items(), fluids.stacks(), back).open();
        } else if (raw == SETTINGS && collector() != null) {
            new FilterMenu(player, device, collector(), lang, index, access, fluids.items(), fluids.stacks(), back).open();
        } else if (raw == FACES) {
            new FacesMenu(player, device, lang, index, access, icon, back).open();
        } else if (raw == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main, back).open();
        }
    }

    /** Shift+clic: cada cosa a su sitio según el filtro de la máquina, entradas o mejoras. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && !gone()
                && SlotClicks.player(event, device)) {
            repaint();
        }
    }
}
