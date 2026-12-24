package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.CraftWork;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.machine.Samples;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/** El patrón de un fabricador automático: un clic con un ítem lo marca sin gastarlo y uno con el cursor vacío lo quita. */
public final class PatternMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "pattern";

    private static final int[] CELLS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int RESULT = 24;
    private static final int BACK = 36;
    private static final int CLEAR = 44;

    private final Device device;
    private final CraftWork work;
    private final LangManager lang;
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> access;
    private final Supplier<RecipeItems> items;
    private final Stacks stacks;
    private final Runnable back;

    public PatternMenu(Player player, Device device, CraftWork work, LangManager lang, ChunkIndex index,
            BiPredicate<Player, Device> access, Supplier<RecipeItems> items, Stacks stacks, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.pattern.title")), 45);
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
        List<String> pattern = work.pattern(device);
        for (int i = 0; i < CELLS.length; i++) {
            setItem(CELLS[i], Samples.icon(pattern.get(i), items.get(), stacks));
        }
        Optional<Crafting.Result> made = work.result(device);
        setItem(RESULT, made.map(Crafting.Result::output).orElseGet(() -> new ItemBuilder(Material.BARRIER)
                .setName(lang.component("menu.pattern.nothing")).setLore(List.of(lang.component("menu.pattern.hint"))).build()));
        setItem(BACK, skin.button(new ItemBuilder(Material.ARROW).setName(lang.component("menu.back")).build()));
        setItem(CLEAR, skin.button(new ItemBuilder(Material.BUCKET).setName(lang.component("menu.pattern.clear")).build()));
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
        if (gone() || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw == BACK) {
            back.run();
            return;
        }
        if (raw == CLEAR) {
            device.data(CraftWork.PATTERN, null);
            build();
            return;
        }
        for (int i = 0; i < CELLS.length; i++) {
            if (CELLS[i] == raw) {
                if (!work.mark(device, i, event.getCursor())) {
                    lang.send(player, "menu.pattern.rejected");
                }
                build();
            }
        }
    }

    /** Para coger de lo suyo el ítem que va a marcar. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        SlotClicks.own(event);
    }
}
