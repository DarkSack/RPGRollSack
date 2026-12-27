package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * El visor básico de recetas: un catálogo y la ficha de una receta, dos vistas de la misma ventana. Los iconos son
 * ítems de verdad (con ids de Utilities que funcionan), así que todo clic se cancela y el menú no da ni quita nada.
 */
public final class RecipeViewerMenu extends InventoryGUI {
    public static final String ID = "recipes";
    private static final Stacks STACKS = Stacks.BUKKIT;
    private static final int PAGE = 45;
    private static final int PREV = 45;
    private static final int SEARCH = 49; // en la ficha, la misma casilla vuelve al catálogo
    private static final int BACK = 49;
    private static final int NEXT = 53;
    private static final int STATION = 23;
    private static final int OUTPUT = 25;
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};

    private final LangManager lang;
    private final Supplier<RecipeRegistry> recipes;
    private final RecipeItems items;
    private final Function<String, ItemStack> stationIcon;
    private final Function<UtilRecipe, List<Component>> notes;
    private final ChatPromptManager prompts;
    private final Function<ItemStack, String> names;
    private String query;
    private int page;
    /** La clave de cada casilla clicable, tal como se dibujó: nunca se deduce del icono. */
    private final Map<Integer, String> keys = new HashMap<>();
    /** La receta que enseña la ficha, tal como se dibujó; null en el catálogo. */
    private UtilRecipe drawn;
    private String detailKey;
    private boolean uses;

    /**
     * @param notes los fluidos y las salidas con suerte de una receta de máquina
     * @param names los demás nombres por los que se encuentra un objeto
     */
    public RecipeViewerMenu(Player player, LangManager lang, Supplier<RecipeRegistry> recipes, RecipeItems items,
            Function<String, ItemStack> stationIcon, Function<UtilRecipe, List<Component>> notes, ChatPromptManager prompts,
            Function<ItemStack, String> names, String query) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.recipes.title")), 54);
        this.lang = lang;
        this.recipes = recipes;
        this.items = items;
        this.stationIcon = stationIcon;
        this.notes = notes;
        this.prompts = prompts;
        this.names = names;
        this.query = query == null ? "" : query.trim();
    }

    /**
     * Vuelve desde el chat, quizá mucho después. isConnected y no isOnline: si salió y volvió a entrar, este Player ya
     * no es el suyo. Ya abierto, open() lanzaría su cierre después de registrarlo y dejaría el menú sin registrar:
     * sus iconos, que son ítems de verdad, se podrían coger.
     */
    private void reopen() {
        if (player.isConnected() && !player.isDead() && GUIListener.getActiveGUI(player) != this) {
            open();
        }
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        keys.clear();
        if (drawn != null && position(options(detailKey, uses)) < 0) {
            drawn = null; // ya no existe, cambió o se negó
        }
        if (drawn == null) {
            catalog(skin);
        } else {
            detail(skin);
        }
    }

    private void filler(MenuSkin skin, int from) {
        for (int i = from; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
    }

    /** Flechas y la casilla 49 (buscar en el catálogo, volver en la ficha) van visibles sobre un hueco del fondo. */
    private ItemStack arrow(String textKey) {
        return new ItemBuilder(Material.ARROW).setName(lang.component(textKey)).build();
    }

    // ---- catálogo ----

    private void catalog(MenuSkin skin) {
        filler(skin, PAGE);
        Map<String, ItemStack> found = matching();
        page = Math.max(0, Math.min(page, (found.size() - 1) / PAGE));
        List<String> shown = found.keySet().stream().skip((long) page * PAGE).limit(PAGE).toList();
        for (int i = 0; i < shown.size(); i++) {
            content(i, shown.get(i), found.get(shown.get(i)));
        }
        if (page > 0) {
            setItem(PREV, arrow("menu.table.prev"));
        }
        List<Component> searchLore = new ArrayList<>();
        if (!query.isEmpty()) {
            // Como componente: lo que escribió el jugador no se interpreta como formato
            searchLore.add(lang.component("menu.table.search_current", "query", Component.text(query)));
        }
        searchLore.add(lang.component("menu.table.search_hint"));
        setItem(SEARCH, new ItemBuilder(Material.COMPASS).setName(lang.component("menu.table.search"))
                .setLore(searchLore).build());
        if ((page + 1) * PAGE < found.size()) {
            setItem(NEXT, arrow("menu.table.next"));
        }
    }

    /** Cada salida una vez, en el orden del registro, si alguna receta permitida la hace y se puede crear su icono. */
    private Map<String, ItemStack> matching() {
        Map<String, ItemStack> out = new LinkedHashMap<>();
        for (UtilRecipe r : recipes.get().all()) {
            Part main = r.shownOutputs().get(0);
            String key = main.key();
            if (out.containsKey(key) || !r.allowed(player)) {
                continue;
            }
            ItemStack icon = items.icon(main);
            if (!STACKS.empty(icon) && RecipeRegistry.matches(query,
                    PlainTextComponentSerializer.plainText().serialize(TableMenu.name(STACKS, icon, key)) + " " + names.apply(icon), key)) {
                out.put(key, icon);
            }
        }
        return out;
    }

    // ---- ficha ----

    private void detail(MenuSkin skin) {
        filler(skin, 0);
        List<UtilRecipe> options = options(detailKey, uses);
        int pos = position(options);
        for (int slot : GRID) {
            setItem(slot, null); // vacías de verdad: el relleno parecería un ingrediente
        }
        List<Part> inputs = drawn.shownInputs();
        // shortcut: una receta sin orden con más de 9 entradas enseña solo las 9 primeras; ampliar si llega alguna.
        for (int i = 0; i < Math.min(GRID.length, inputs.size()); i++) {
            Part p = inputs.get(i);
            content(GRID[i], p.key(), items.icon(p)); // un hueco o una clave que no se crea queda vacío
        }
        Part main = drawn.shownOutputs().get(0);
        content(OUTPUT, main.key(), items.icon(main));
        setItem(STATION, station(pos + 1, options.size()));
        if (pos > 0) {
            setItem(PREV, arrow("menu.recipes.prev"));
        }
        Component item = TableMenu.name(STACKS, items.icon(new Part(detailKey, 1)), detailKey);
        setItem(BACK, new ItemBuilder(Material.BARRIER).setName(lang.component("menu.recipes.back"))
                .setLore(List.of(lang.component(uses ? "menu.recipes.mode_uses" : "menu.recipes.mode_make", "item", item)))
                .build());
        if (pos < options.size() - 1) {
            setItem(NEXT, arrow("menu.recipes.next"));
        }
    }

    /** El icono de la estación con su nivel, su coste y «receta x de n»; nunca se toca el ítem que da la función. */
    private ItemStack station(int n, int total) {
        List<Component> lore = new ArrayList<>();
        ItemStack icon;
        if (UtilRecipe.CRAFTING.equals(drawn.station())) {
            icon = new ItemBuilder(Material.CRAFTING_TABLE).build();
        } else {
            ItemStack base = stationIcon.apply(drawn.station());
            icon = !STACKS.empty(base) ? base.clone()
                    : new ItemBuilder(Material.CRAFTING_TABLE).setName(lang.component("device." + drawn.station()
                            + ".name")).build();
            lore.add(lang.component("menu.recipes.tier", "tier", drawn.tier()));
            if (drawn.energy() > 0) {
                lore.add(lang.component("menu.table.cost", "energy", UtilitiesItems.number(drawn.energy())));
            }
            if (drawn.ticks() > 0) {
                lore.add(lang.component("recipe_viewer.time", "seconds", drawn.seconds()));
                lore.addAll(notes.apply(drawn));
            }
        }
        lore.add(lang.component("menu.recipes.counter", "n", n, "total", total));
        icon.lore(lore);
        return icon;
    }

    /** Las recetas que se enseñan de {@code key}: permitidas y con icono de salida. */
    private List<UtilRecipe> options(String key, boolean uses) {
        RecipeRegistry registry = recipes.get();
        return (uses ? registry.using(key) : registry.making(key)).stream()
                .filter(r -> r.allowed(player) && !STACKS.empty(items.icon(r.shownOutputs().get(0)))).toList();
    }

    /** Dónde está la receta dibujada entre las de ahora; -1 si ya no existe, cambió o se negó. */
    private int position(List<UtilRecipe> options) {
        return options.indexOf(drawn);
    }

    /** Una casilla de contenido: sin {@code skin.button} (con menús dibujados quedaría invisible) y con su clave. */
    private void content(int slot, String key, ItemStack icon) {
        if (STACKS.empty(icon)) {
            return;
        }
        icon.lore(List.of(lang.component("menu.recipes.hint")));
        setItem(slot, icon);
        keys.put(slot, key);
    }

    // ---- clics ----

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType click = event.getClick();
        // Exacto y no isLeftClick(), que también incluye el doble clic y Mayús
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        if (drawn != null && position(options(detailKey, uses)) < 0) {
            build(); // la receta que se veía ya no vale: vuelve al catálogo sin hacer lo que se pidió
            return;
        }
        int slot = event.getRawSlot();
        String key = keys.get(slot);
        if (key != null) {
            show(key, click == ClickType.RIGHT);
        } else if (click == ClickType.LEFT && drawn != null) {
            detailButton(slot);
        } else if (drawn == null) {
            catalogButton(slot, click);
        }
    }

    private void show(String key, boolean uses) {
        List<UtilRecipe> options = options(key, uses);
        if (options.isEmpty()) {
            lang.send(player, "menu.recipes.none");
            return;
        }
        detailKey = key;
        this.uses = uses;
        drawn = options.get(0);
        build();
    }

    private void catalogButton(int slot, ClickType click) {
        if (slot == SEARCH) {
            if (click == ClickType.RIGHT) {
                search("");
                build();
            } else {
                close();
                prompts.promptKey(player, "menu.table.prompt", text -> { // en el hilo principal
                    search(text.trim());
                    reopen();
                });
            }
        } else if (click == ClickType.LEFT && (slot == PREV || slot == NEXT)) {
            page += slot == NEXT ? 1 : -1;
            build(); // recorta la página si no existe
        }
    }

    private void search(String text) {
        query = text;
        page = 0;
    }

    private void detailButton(int slot) {
        if (slot == BACK) {
            drawn = null;
            build();
        } else if (slot == PREV || slot == NEXT) {
            List<UtilRecipe> options = options(detailKey, uses);
            int target = position(options) + (slot == NEXT ? 1 : -1);
            if (target >= 0 && target < options.size()) {
                drawn = options.get(target);
                build();
            }
        }
    }
}
