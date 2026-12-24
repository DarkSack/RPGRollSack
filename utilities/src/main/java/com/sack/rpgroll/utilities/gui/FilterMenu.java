package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.ItemCollector;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/** Lo que coge o deja un recolector de objetos: nueve marcas, que no gastan el ítem, y qué hacer con ellas. */
public final class FilterMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "filter";
    /** Las marcas llenan la fila del medio. */
    private static final int FIRST = 9;
    private static final int BACK = 18;
    private static final int MODE = 22;

    private final Device device;
    private final ItemCollector work;
    private final LangManager lang;
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> access;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Runnable back;

    public FilterMenu(Player player, Device device, ItemCollector work, LangManager lang, ChunkIndex index,
            BiPredicate<Player, Device> access, Supplier<RecipeItems> items, Stacks stacks, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.filter.title")), 27);
        this.device = device;
        this.work = work;
        this.lang = lang;
        this.index = index;
        this.access = access;
        this.items = items;
        this.stacks = stacks;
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
        List<String> marks = ItemCollector.marks(device);
        for (int i = 0; i < ItemCollector.MARKS; i++) {
            setItem(FIRST + i, Samples.icon(marks.get(i), items.get(), stacks));
        }
        boolean except = ItemCollector.except(device);
        setItem(MODE, new ItemBuilder(except ? Material.BARRIER : Material.HOPPER)
                .setName(lang.component(except ? "menu.filter.except" : "menu.filter.only"))
                .setLore(List.of(lang.component("menu.filter.hint"), lang.component("menu.filter.mode_hint"))).build());
        setItem(BACK, skin.button(new ItemBuilder(Material.ARROW).setName(lang.component("menu.back")).build()));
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
        int raw = event.getRawSlot();
        if (raw == BACK) {
            back.run();
            return;
        }
        if (raw == MODE) {
            ItemCollector.toggle(device);
        } else if (raw < FIRST || raw >= FIRST + ItemCollector.MARKS) {
            return;
        } else if (!work.mark(device, raw - FIRST, event.getCursor())) {
            lang.send(player, "menu.filter.full");
        }
        build();
    }

    /** Para coger de lo suyo el ítem que va a marcar. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        SlotClicks.own(event);
    }
}
