package com.sack.rpgroll.items.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemDefinition;
import com.sack.rpgroll.items.core.ItemFactory;
import com.sack.rpgroll.items.core.ItemFiles;
import com.sack.rpgroll.items.core.ItemManager;
import com.sack.rpgroll.items.gui.editor.EditorSession;
import com.sack.rpgroll.items.gui.editor.ItemEditorHubGUI;
import com.sack.rpgroll.items.pack.PackManager;
import com.sack.rpgroll.items.pack.PackSelectorGUI;
import com.sack.rpgroll.items.rarity.RarityManager;
import com.sack.rpgroll.items.registry.StatRegistry;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * Navegador de ítems: grid paginado con la apariencia real de cada ítem
 * como ícono, filtro por categoría, y búsqueda por nombre/id. Click
 * izquierdo entrega el ítem, click derecho abre el editor completo.
 */
public class ItemBrowserGUI extends PaginatedGUI {

    public static final String BACKGROUND = "items_admin";
    public static final int SIZE = 54;
    public static final int CONTENT_SLOTS = 36;

    public static final int CATEGORY_ROW_START = 36;
    public static final int MAX_CATEGORY_BUTTONS = 8;

    /** Las siguientes categorías, si no caben todas. */
    public static final int MORE_CATEGORIES_SLOT = 44;
    public static final int PREV_SLOT = 45;
    public static final int NEW_SLOT = 46;
    public static final int SEARCH_SLOT = 48;
    public static final int ALL_CATEGORIES_SLOT = 49;
    public static final int CLEAR_SEARCH_SLOT = 50;
    public static final int NEXT_SLOT = 53;

    private final ItemManager itemManager;
    private final ItemFactory itemFactory;
    private final RarityManager rarityManager;
    private final StatRegistry statRegistry;
    private final ChatPromptManager chatPromptManager;
    private final PackManager packManager;
    private final Plugin plugin;
    private final LangManager langManager;

    private List<ItemDefinition> filtered = List.of();
    private List<String> categories = List.of();
    private int categoryPage;
    private String activeCategory = null;
    private String searchText = "";

    public ItemBrowserGUI(Player player, ItemManager itemManager, ItemFactory itemFactory,
            RarityManager rarityManager, StatRegistry statRegistry, ChatPromptManager chatPromptManager,
            PackManager packManager, Plugin plugin) {

        super(player, ItemMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.browser.title")), SIZE,
                CONTENT_SLOTS);

        this.itemManager = itemManager;
        this.itemFactory = itemFactory;
        this.rarityManager = rarityManager;
        this.statRegistry = statRegistry;
        this.chatPromptManager = chatPromptManager;
        this.packManager = packManager;
        this.plugin = plugin;
        this.langManager = chatPromptManager.lang();

    }

    private void recomputeCategories() {

        Set<String> unique = new LinkedHashSet<>();
        for (ItemDefinition definition : itemManager.getAll()) {
            unique.add(definition.pack());
        }

        categories = new ArrayList<>(unique);
    }

    private void applyFilters() {

        List<ItemDefinition> all = new ArrayList<>(itemManager.getAll());

        filtered = all.stream()
                .filter(def -> activeCategory == null || def.pack().equalsIgnoreCase(activeCategory))
                .filter(def -> searchText.isBlank()
                        || def.id().toLowerCase().contains(searchText)
                        || def.displayName().toLowerCase().contains(searchText))
                .toList();

    }

    @Override
    public void build() {
        recomputeCategories(); // al volver del editor o de crear, ya cambiaron
        applyFilters();
        super.build();
    }

    /** Con otro filtro, desde la primera página. */
    private void filterAgain() {
        page = 0;
        build();
    }

    @Override
    protected int totalItemCount() {
        return filtered.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {
        setItem(contentSlot, itemFactory.create(filtered.get(absoluteIndex)));
    }

    @Override
    protected void renderExtras() {

        if (categoryPage * MAX_CATEGORY_BUTTONS >= categories.size()) {
            categoryPage = 0;
        }
        List<String> shown = shownCategories();
        for (int i = 0; i < shown.size(); i++) {

            String category = shown.get(i);
            boolean active = category.equalsIgnoreCase(activeCategory);

            setItem(CATEGORY_ROW_START + i, new ItemBuilder(active ? Material.CHEST : Material.BARREL)
                    .setName(Component.text(category, active ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                    .build());
        }

        if (categories.size() > MAX_CATEGORY_BUTTONS) {
            setItem(MORE_CATEGORIES_SLOT, ItemMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(langManager.component("gui.browser.more_categories")).build(), "next"));
        }

        setItem(PREV_SLOT, hasPreviousPage()
                ? ItemMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(langManager.component("gui.browser.prev")).build(), "previous")
                : ItemMenus.filler());

        setItem(NEXT_SLOT, hasNextPage()
                ? ItemMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(langManager.component("gui.browser.next")).build(), "next")
                : ItemMenus.filler());

        setItem(SEARCH_SLOT, ItemMenus.button(new ItemBuilder(Material.COMPASS)
                .setName(langManager.component("gui.browser.search_label"))
                .setLore(searchText.isBlank()
                        ? langManager.component("gui.browser.no_filter")
                        : langManager.component("gui.browser.filter", "text", searchText))
                .build()));

        setItem(ALL_CATEGORIES_SLOT, ItemMenus.button(new ItemBuilder(activeCategory == null
                ? Material.LIME_DYE : Material.GRAY_DYE)
                .setName(langManager.component("gui.browser.all_categories"))
                .build()));

        setItem(CLEAR_SEARCH_SLOT, ItemMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(langManager.component("gui.browser.clear_search"))
                .build()));

        setItem(NEW_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(langManager.component("gui.browser.create_new"))
                .build()));
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {

        ItemDefinition definition = filtered.get(absoluteIndex);

        if (event.getClick() == ClickType.RIGHT) {

            EditorSession session = new EditorSession(definition, itemFactory, itemManager, rarityManager,
                    statRegistry, chatPromptManager, plugin);

            new ItemEditorHubGUI(player, session).open();
            return;
        }

        ItemStack item = itemFactory.create(definition);
        var leftover = player.getInventory().addItem(item);
        leftover.values().forEach(remaining -> player.getWorld().dropItemNaturally(player.getLocation(), remaining));

        langManager.send(player, "gui.browser.received", "item", definition.displayName());
    }

    @Override
    protected void onExtraClick(InventoryClickEvent event) {

        int slot = event.getSlot();

        List<String> shown = shownCategories();
        if (slot >= CATEGORY_ROW_START && slot < CATEGORY_ROW_START + shown.size()) {
            activeCategory = shown.get(slot - CATEGORY_ROW_START);
            filterAgain();
            return;
        }

        switch (slot) {
            case MORE_CATEGORIES_SLOT -> {
                categoryPage++;
                build();
            }
            case PREV_SLOT -> previousPage();
            case NEXT_SLOT -> nextPage();
            case SEARCH_SLOT -> promptSearch();
            case NEW_SLOT -> promptNewItem();
            case ALL_CATEGORIES_SLOT -> {
                activeCategory = null;
                filterAgain();
            }
            case CLEAR_SEARCH_SLOT -> {
                searchText = "";
                filterAgain();
            }
            default -> {
            }
        }
    }

    private List<String> shownCategories() {
        return categories.stream().skip((long) categoryPage * MAX_CATEGORY_BUTTONS).limit(MAX_CATEGORY_BUTTONS)
                .toList();
    }

    private void promptSearch() {
        chatPromptManager.prompt(player, langManager.raw("gui.browser.prompt_search"), value -> {
            searchText = value.trim().toLowerCase();
            filterAgain();
        });
    }

    private void promptNewItem() {
        chatPromptManager.prompt(player, langManager.raw("gui.browser.prompt_new_item"), idValue -> {

            String id = idValue.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (!ItemFiles.isId(id) || itemManager.exists(id)) {
                langManager.send(player, "gui.browser.invalid_id");
                return;
            }

            new PackSelectorGUI(player, packManager, chatPromptManager, pack -> {

                ItemDefinition definition = new ItemDefinition(id, pack, Material.PAPER, id, null, null, null, null,
                        null, false, null, null, null, null, null, null, null, null, null, null, null, null, null,
                        null, null, null, 0, 0, null);

                EditorSession session = new EditorSession(definition, itemFactory, itemManager, rarityManager,
                        statRegistry, chatPromptManager, plugin);

                new ItemEditorHubGUI(player, session).open();
            }).open();
        });
    }

}
