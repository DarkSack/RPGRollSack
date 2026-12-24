package com.sack.rpgroll.sackresourcepack.gui;

import com.sack.rpgroll.sackresourcepack.build.BuildEngine;
import com.sack.rpgroll.sackresourcepack.gui.AssetIndex.Entry;
import com.sack.rpgroll.sackresourcepack.gui.AssetIndex.Type;
import com.sack.rpgroll.sackresourcepack.gui.util.ItemBuilder;
import com.sack.rpgroll.sackresourcepack.lang.LangManager;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Locale;

/**
 * Explorador de todos los assets del pack ya construido — paginado, filtrable por tipo. Las definiciones de ítem
 * ({@code items/}) se ven con su propio modelo si el jugador tiene el paquete; el resto muestra su información en el
 * lore, porque Bukkit no tiene forma de previsualizarlo.
 */
public class AssetBrowserGUI extends InventoryGUI {

    static final String ID = "assets";
    static final int SIZE = 45;
    static final int PER_PAGE = 36;

    static final int PREV_SLOT = 38;
    static final int FILTER_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final Plugin plugin;
    private final BuildEngine buildEngine;
    private final LangManager lang;
    private final SrpMenus menus;
    private final Runnable onBack;

    private List<Entry> allEntries = List.of();
    private List<Entry> filteredEntries = List.of();
    private Type filter = Type.ALL;
    private int page = 0;

    public AssetBrowserGUI(Player player, Plugin plugin, BuildEngine buildEngine, LangManager lang, SrpMenus menus,
            Runnable onBack) {
        super(player, menus.title(ID, lang.component("gui.asset-browser.title")), SIZE);
        this.plugin = plugin;
        this.buildEngine = buildEngine;
        this.lang = lang;
        this.menus = menus;
        this.onBack = onBack;
    }

    /** Se abre vacío y se llena al leer el índice, fuera del hilo del servidor. */
    @Override
    public void open() {
        super.open();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<Entry> entries = AssetIndex.read(buildEngine.getZipFile());
            Bukkit.getScheduler().runTask(plugin, () -> {
                allEntries = entries;
                build();
            });
        });
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, menus.filler());
        }

        filteredEntries = filter == Type.ALL ? allEntries
                : allEntries.stream().filter(entry -> entry.type() == filter).toList();

        int totalPages = Math.max(1, (filteredEntries.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, totalPages - 1));

        int start = page * PER_PAGE;

        for (int i = 0; i < PER_PAGE && start + i < filteredEntries.size(); i++) {
            setItem(i, buildEntryItem(filteredEntries.get(start + i)));
        }

        setItem(FILTER_SLOT, menus.button(ItemBuilder.of(Material.HOPPER,
                lang.raw("gui.asset-browser.filter-name", "filter", typeName(filter)), NamedTextColor.YELLOW,
                lang.raw("gui.asset-browser.filter-lore-1"), lang.raw("gui.asset-browser.filter-lore-2"),
                lang.raw("gui.asset-browser.filter-count", "count", filteredEntries.size()))));

        if (page > 0) {
            setItem(PREV_SLOT, menus.model(
                    ItemBuilder.of(Material.ARROW, lang.raw("gui.prev-page"), NamedTextColor.GRAY), SrpMenus.PREVIOUS));
        }

        if (page < totalPages - 1) {
            setItem(NEXT_SLOT, menus.model(
                    ItemBuilder.of(Material.ARROW, lang.raw("gui.next-page"), NamedTextColor.GRAY), SrpMenus.NEXT));
        }

        setItem(BACK_SLOT, menus.button(ItemBuilder.backButton(lang.raw("gui.back"))));
    }

    private String typeName(Type type) {
        return lang.raw("gui.asset-browser.type-" + type.name().toLowerCase(Locale.ROOT));
    }

    private ItemStack buildEntryItem(Entry entry) {

        Material icon = switch (entry.type()) {
            case ITEMS -> Material.ITEM_FRAME;
            case MODELS -> Material.LEATHER_HELMET;
            case TEXTURES -> Material.PAINTING;
            case SOUNDS -> Material.NOTE_BLOCK;
            case FONT -> Material.WRITABLE_BOOK;
            case LANG -> Material.BOOK;
            case PARTICLES -> Material.BLAZE_POWDER;
            default -> Material.PAPER;
        };

        ItemStack item = ItemBuilder.of(icon, entry.fileName(), NamedTextColor.WHITE,
                lang.raw("gui.asset-browser.entry-path", "path", entry.path()),
                lang.raw("gui.asset-browser.entry-type", "type", typeName(entry.type())),
                lang.raw("gui.asset-browser.entry-owner", "owner", buildEngine.owner(entry.path())),
                lang.raw("gui.asset-browser.entry-size", "size", humanSize(entry.size())));

        NamespacedKey model = player.hasResourcePack() ? entry.itemModel() : null;
        return model == null ? item : ItemBuilder.withModel(item, model);
    }

    private String humanSize(long bytes) {

        if (bytes < 1024) {
            return bytes + " B";
        }

        if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }

        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        switch (event.getSlot()) {
            case FILTER_SLOT -> {
                Type[] values = Type.values();
                filter = values[(filter.ordinal() + 1) % values.length];
                page = 0;
                build();
            }
            case PREV_SLOT -> {
                page--;
                build();
            }
            case NEXT_SLOT -> {
                page++;
                build();
            }
            case BACK_SLOT -> onBack.run();
            default -> {
            }
        }
    }

}
