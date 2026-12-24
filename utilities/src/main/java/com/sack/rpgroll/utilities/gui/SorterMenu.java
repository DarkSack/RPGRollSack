package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.machine.SorterType;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Las caras de un clasificador, una por fila: la primera casilla cambia su modo y las otras ocho son los ítems que van por
 * ella. Marcar no gasta el ítem. Ocupa el menú entero: se sale cerrándolo.
 */
public final class SorterMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "sorter";
    private static final int ROW = 9;

    private final Device device;
    private final SorterType type;
    private final LangManager lang;
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> access;
    private final Function<String, ItemStack> icon;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;

    /** @param icon como en {@link MachineMenu} */
    public SorterMenu(Player player, Device device, LangManager lang, ChunkIndex index, BiPredicate<Player, Device> access,
            Function<String, ItemStack> icon, Supplier<RecipeItems> items, Stacks stacks) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.sorter.title")), 54);
        this.device = device;
        this.type = (SorterType) device.type;
        this.lang = lang;
        this.index = index;
        this.access = access;
        this.icon = icon;
        this.items = items;
        this.stacks = stacks;
    }

    @Override
    public Device device() {
        return device;
    }

    @Override
    public void build() {
        clear();
        List<BlockPos> around = device.pos.neighbours();
        for (int face = 0; face < around.size(); face++) {
            List<String> marks = SorterType.marks(device, face);
            String what = Faces.mode(device, face) != Faces.Mode.OUT ? "menu.sorter.closed"
                    : marks.stream().allMatch(Objects::isNull) ? "menu.sorter.rest" : "menu.sorter.marked";
            setItem(face * ROW, FacesMenu.faceItem(lang, device, face, index.at(around.get(face)).orElse(null), icon,
                    lang.component(what)));
            for (int i = 0; i < SorterType.MARKS; i++) {
                setItem(face * ROW + 1 + i, Samples.icon(marks.get(i), items.get(), stacks));
            }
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
        int raw = event.getRawSlot();
        if (raw < 0 || raw >= inventory.getSize() || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        if (raw % ROW == 0) {
            Faces.cycle(device, raw / ROW);
        } else if (!type.mark(device, raw / ROW, raw % ROW - 1, event.getCursor())) {
            lang.send(player, "menu.sorter.full");
        }
        build();
    }

    /** Para coger de lo suyo el ítem que va a marcar. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        SlotClicks.own(event);
    }
}
