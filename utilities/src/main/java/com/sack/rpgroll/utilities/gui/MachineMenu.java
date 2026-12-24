package com.sack.rpgroll.utilities.gui;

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
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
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
    private static final int STATE = 45;
    private static final int OWNER = 47;
    private static final int INFO = 49;
    private static final int FACES = 51;
    private static final int ACCESS = 53;

    private final Device device;
    private final MachineType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Function<String, ItemStack> icon;
    private final FluidIcons fluids;

    /**
     * @param device uno de tipo {@link MachineType}
     * @param icon   un ítem nuevo de un tipo de dispositivo, o null si ya no existe; para las caras
     */
    public MachineMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access, Function<String, ItemStack> icon, FluidIcons fluids) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(((MachineType) device.type).menu(), lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.type = (MachineType) device.type;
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
        return slot >= MachineType.UPGRADE || slot < type.spec().inputSlots()
                || slot >= MachineType.OUTPUT && slot < MachineType.OUTPUT + type.spec().outputSlots();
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
                setItem(TANKS[i], fluids.tank(device.fluids, i));
            }
        }
        setItem(PROGRESS, progressItem());
        setItem(STATE, DeviceMenu.stateItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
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
        UtilRecipe pick = type.picked(device);
        if (pick != null || !type.options(device).isEmpty()) {
            lore.add(lang.component("menu.machine.pick", "recipe",
                    pick == null ? lang.component("menu.machine.pick_auto") : fluids.output(pick)));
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
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) { // isLeftClick incluye el doble clic
            return;
        }
        int tank = tank(raw);
        if (tank >= 0) {
            if (fluids.click(event, player, device, tank)) {
                repaint();
            }
            return;
        }
        if (raw == PROGRESS) {
            type.pick(device, event.getClick() == ClickType.LEFT ? 1 : -1);
            repaint();
            return;
        }
        Runnable back = () -> new MachineMenu(player, device, lang, index, trust, main, access, icon, fluids).open();
        if (raw == FACES) {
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
