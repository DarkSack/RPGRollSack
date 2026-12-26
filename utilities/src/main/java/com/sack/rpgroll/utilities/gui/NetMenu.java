package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.EndWork;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.function.Function;

/** La red de tuberías de una pieza: sus extremos, lo que movió cada uno en el último minuto y por qué está parado. Solo se mira. */
public final class NetMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "pipe_network";
    private static final int PAGE = 45;
    private static final int PREVIOUS = 45;
    private static final int INFO = 49;
    private static final int NEXT = 53;

    private final Device device;
    private final LangManager lang;
    private final DeviceGrid grid;
    private final EndWork work;
    private final PipeStats stats;
    private final Function<String, ItemStack> icons;
    private int page;

    /** @param icons el ítem de un tipo de dispositivo, por su id */
    public NetMenu(Player player, Device device, LangManager lang, DeviceGrid grid, EndWork work, PipeStats stats,
            Function<String, ItemStack> icons) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.pipe_network.title")), 54);
        this.device = device;
        this.lang = lang;
        this.grid = grid;
        this.work = work;
        this.stats = stats;
        this.icons = icons;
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
        Pipes.View net = Pipes.view(grid, device.pos);
        List<Device> ends = net == null ? List.of() : net.ends();
        int pages = Math.max(1, (ends.size() + PAGE - 1) / PAGE);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < PAGE && page * PAGE + i < ends.size(); i++) {
            setItem(i, end(ends.get(page * PAGE + i)));
        }
        if (page > 0) {
            setItem(PREVIOUS, new ItemBuilder(Material.ARROW).setName(lang.component("menu.pipe_network.previous")).build());
        }
        if (page < pages - 1) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.pipe_network.next")).build());
        }
        setItem(INFO, new ItemBuilder(Material.BOOK).setName(lang.component("menu.pipe_network.info")).setLore(List.of(
                lang.component("menu.pipe_network.pipes", "count", net == null ? 0 : net.pipes()),
                lang.component("menu.pipe_network.ends", "count", ends.size()),
                lang.component("menu.pipe_network.machines", "count", net == null ? 0 : net.machines()))).build());
    }

    private ItemStack end(Device d) {
        ItemStack icon = icons.apply(d.type.id());
        if (icon == null) {
            return new ItemBuilder(Material.HOPPER).setName(lang.component("menu.pipe_network.end", "type", d.type.id())).build();
        }
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(lang.component("menu.pipe_network.end", "type", UtilitiesItems.typeName(lang, d.type.id())));
        meta.lore(List.of(EndMenu.whyLine(lang, d, work), lang.component("menu.end.moved", "count", stats.lastMinute(d)),
                lang.component("menu.pipe_network.at", "x", d.pos.x(), "y", d.pos.y(), "z", d.pos.z())));
        icon.setItemMeta(meta);
        return icon;
    }

    @Override
    public void refreshEnergy() {
        build();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        if (event.getRawSlot() == PREVIOUS) {
            page--;
        } else if (event.getRawSlot() == NEXT) {
            page++;
        } else {
            return;
        }
        build();
    }
}
