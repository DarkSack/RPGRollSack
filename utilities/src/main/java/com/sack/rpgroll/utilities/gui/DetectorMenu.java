package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.world.DetectorType;
import com.sack.rpgroll.utilities.world.ZoneWorld.Counted;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;

/** El menú de un detector: qué cuenta, con qué número lo compara y lo que ve ahora. */
public final class DetectorMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "detector";
    private static final int WHAT = 10;
    private static final int COMPARE = 12;
    private static final int NUMBER = 14;
    private static final int SEEN = 16;
    private static final int STATE = 18;
    private static final int OWNER = 20;
    private static final int INFO = 22;
    private static final int ACCESS = 26;

    private final Device device;
    private final DetectorType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;

    /** @param device uno de tipo {@link DetectorType} */
    public DetectorMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 27);
        this.device = device;
        this.type = (DetectorType) device.type;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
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
        setItem(OWNER, DeviceMenu.ownerItem(lang, device));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        repaint();
    }

    private void repaint() {
        Counted what = DetectorType.counted(device);
        setItem(WHAT, new ItemBuilder(switch (what) {
            case PLAYERS -> Material.PLAYER_HEAD;
            case MONSTERS -> Material.ZOMBIE_HEAD;
            case ANIMALS -> Material.WHEAT;
            case ITEMS -> Material.CHEST;
        }).setName(lang.component("menu.detector.counts", "what", lang.raw("menu.detector." + what.name().toLowerCase(Locale.ROOT))))
                .setLore(List.of(lang.component("menu.detector.change"))).build());
        int number = DetectorType.number(device);
        boolean fewer = DetectorType.fewer(device);
        setItem(COMPARE, new ItemBuilder(fewer ? Material.REDSTONE_TORCH : Material.REDSTONE)
                .setName(lang.component(fewer ? "menu.detector.fewer_than" : "menu.detector.at_least", "number", number))
                .setLore(List.of(lang.component("menu.detector.change"))).build());
        setItem(NUMBER, new ItemBuilder(Material.REPEATER).setName(lang.component("menu.detector.number", "number", number))
                .setLore(List.of(lang.component("menu.detector.number_hint"), lang.component("menu.detector.number_fast"))).build());
        int seen = type.seen(device);
        setItem(SEEN, new ItemBuilder(Material.SPYGLASS).setName(seen < 0 ? lang.component("menu.detector.unseen")
                : lang.component("menu.detector.seen", "count", seen)).build());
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
        event.setCancelled(true);
        String why = DeviceMenu.invalid(player, device, index, access);
        if (why != null) {
            lang.send(player, why);
            close();
            return;
        }
        int step = switch (event.getClick()) {
            case LEFT -> 1;
            case RIGHT -> -1;
            case SHIFT_LEFT -> 8;
            case SHIFT_RIGHT -> -8;
            default -> 0;
        };
        if (step == 0) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw == NUMBER) {
            DetectorType.number(device, DetectorType.number(device) + step);
        } else if (raw == WHAT) {
            DetectorType.counted(device, Integer.signum(step));
        } else if (raw == COMPARE) {
            DetectorType.flip(device);
        } else if (raw == ACCESS && AccessMenu.canChange(player, device)) {
            new AccessMenu(player, device, lang, index, trust, main,
                    () -> new DetectorMenu(player, device, lang, index, trust, main, access).open()).open();
            return;
        } else {
            return;
        }
        repaint();
    }
}
