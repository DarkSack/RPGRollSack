package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.fluid.OneTankType;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * El menú de un bloque con un solo depósito (tanque, bomba y generador de combustión): el depósito y sus dos cubos. Como en
 * {@link DeviceMenu}, ningún clic vanilla llega a las ranuras.
 */
public final class FluidDeviceMenu extends InventoryGUI implements DeviceGui {
    private static final int FIXED = 4;
    private static final int BUCKET_IN = 11;
    private static final int TANK = 13;
    private static final int BUCKET_OUT = 15;
    private static final int STATE = 18;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    private static final int FACES = 24;
    private static final int ACCESS = 26;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Function<String, ItemStack> icon;
    private final FluidIcons fluids;
    private final boolean experience;

    /**
     * @param device uno de tipo {@link OneTankType}
     * @param icon   como en {@link MachineMenu}
     */
    public FluidDeviceMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access, Function<String, ItemStack> icon, FluidIcons fluids) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(((OneTankType) device.type).menu(), lang.component("menu.fluid.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.icon = icon;
        this.fluids = fluids;
        this.experience = device.type instanceof TankType t && Experience.FLUID.equals(t.only());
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

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        setItem(FACES, new ItemBuilder(Material.HOPPER).setName(lang.component("menu.machine.faces"))
                .setLore(List.of(lang.component("menu.machine.faces_hint"))).build());
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        repaint();
    }

    /** Lo que cambia solo. */
    private void repaint() {
        if (!experience) { // no va en cubos
            setItem(BUCKET_IN, device.inventory.get(OneTankType.BUCKET_IN));
            setItem(BUCKET_OUT, device.inventory.get(OneTankType.BUCKET_OUT));
        }
        setItem(TANK, fluids.tank(device, 0));
        if (device.type instanceof TankType t && t.only() == null) {
            setItem(FIXED, fluids.choice("menu.fluid.fixed", t.fixed(device)));
        }
        setItem(STATE, DeviceMenu.stateItem(lang, device));
        setItem(INFO, DeviceMenu.infoItem(lang, device));
    }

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
        ItemStack cursor = event.getCursor();
        if (!experience && (raw == BUCKET_IN || raw == BUCKET_OUT && (cursor == null || cursor.isEmpty()))) { // de la salida solo se retira
            SlotClicks.device(event, player, device, raw == BUCKET_IN ? OneTankType.BUCKET_IN : OneTankType.BUCKET_OUT);
            repaint();
            return;
        }
        if (raw == TANK) {
            if (fluids.click(event, player, device, 0)) {
                repaint();
            }
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) { // isLeftClick incluye el doble clic
            return;
        }
        Runnable back = () -> new FluidDeviceMenu(player, device, lang, index, trust, main, access, icon, fluids).open();
        if (raw == FIXED && device.type instanceof TankType t && t.only() == null) {
            t.fix(device, event.getClick() == ClickType.LEFT ? 1 : -1);
            repaint();
        } else if (raw == FACES) {
            new FacesMenu(player, device, lang, index, access, icon, back).open();
        } else if (raw == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main, back).open();
        }
    }

    /** Shift+clic: un cubo, a su ranura. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && !gone()
                && SlotClicks.player(event, device)) {
            repaint();
        }
    }
}
