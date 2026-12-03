package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** Qué cara de la máquina mete, cuál saca y cuál está cerrada. */
public final class FacesMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "faces";

    /** En el orden de {@link Faces}. */
    private static final int[] SLOTS = {10, 11, 12, 14, 15, 16};
    private static final List<String> NAMES = List.of("north", "south", "east", "west", "up", "down");
    private static final int BACK = 22;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> access;
    private final Function<String, ItemStack> icon;
    private final Runnable back;

    /** @param icon como en {@link MachineMenu} */
    public FacesMenu(Player player, Device device, LangManager lang, ChunkIndex index, BiPredicate<Player, Device> access,
            Function<String, ItemStack> icon, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.faces.title")), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.access = access;
        this.icon = icon;
        this.back = back;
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
        List<BlockPos> around = device.pos.neighbours();
        for (int face = 0; face < SLOTS.length; face++) {
            setItem(SLOTS[face], faceItem(face, index.at(around.get(face)).orElse(null))); // sin skin.button: es contenido
        }
        setItem(BACK, skin.button(new ItemBuilder(Material.ARROW).setName(lang.component("menu.back")).build()));
    }

    private ItemStack faceItem(int face, Device neighbour) {
        Faces.Mode mode = Faces.mode(device, face);
        Component name = lang.component("menu.faces.face", "face", lang.raw("face." + NAMES.get(face)),
                "mode", lang.raw("face_mode." + mode.name().toLowerCase(Locale.ROOT)));
        List<Component> lore = List.of(neighbour == null ? lang.component("menu.faces.nobody")
                : lang.component("menu.faces.neighbour", "type", UtilitiesItems.typeName(lang, neighbour.type.id())),
                lang.component("menu.faces.hint"));
        ItemStack item = neighbour == null ? null : icon.apply(neighbour.type.id());
        if (item == null) {
            return new ItemBuilder(switch (mode) {
                case IN -> Material.LIME_STAINED_GLASS;
                case OUT -> Material.ORANGE_STAINED_GLASS;
                case OFF -> Material.GRAY_STAINED_GLASS;
            }).setName(name).setLore(lore).build();
        }
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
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
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) { // isLeftClick incluye el doble clic
            return;
        }
        int slot = event.getRawSlot();
        if (slot == BACK) {
            back.run();
            return;
        }
        for (int face = 0; face < SLOTS.length; face++) {
            if (SLOTS[face] == slot) {
                Faces.cycle(device, face);
                build();
            }
        }
    }
}
