package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.recipe.PotionKeys;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.TableCrafter;
import com.sack.rpgroll.utilities.recipe.TableType;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Las recetas de una mesa. Fabrica con lo que lleva el jugador en sus 36 casillas y nunca guarda ítems: los iconos
 * solo se miran, y todo clic se cancela.
 */
public final class TableMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "table";
    private static final int BULK = 64;
    private static final int PAGE = 45;
    private static final int PREV = 45;
    private static final int SEARCH = 48;
    private static final int ENERGY = 49;
    private static final int ACCESS = 52;
    private static final int NEXT = 53;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Supplier<RecipeRegistry> recipes;
    private final RecipeItems items;
    private final Stacks stacks;
    private final ChatPromptManager prompts;
    private final Function<ItemStack, String> names;
    private String query;
    private int page;
    private List<UtilRecipe> shown = List.of(); // la receta de cada casilla, tal como se enseñó

    /** @param names los demás nombres por los que se encuentra un objeto */
    public TableMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access, Supplier<RecipeRegistry> recipes, RecipeItems items,
            Stacks stacks, ChatPromptManager prompts, Function<ItemStack, String> names, String query) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(((TableType) device.type).menu(), lang.component("menu.table.title", "type",
                UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.recipes = recipes;
        this.items = items;
        this.stacks = stacks;
        this.prompts = prompts;
        this.names = names;
        this.query = query;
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

    /**
     * Vuelve desde el chat o desde el menú de acceso, quizá mucho después: se comprueba todo otra vez. isConnected y
     * no isOnline: si salió y volvió a entrar, este Player ya no es el suyo. Muerto o lejos no pasa nada, ni el aviso.
     */
    private void reopen() {
        // Ya abierto, open() lanzaría su cierre después de registrarlo: quedaría sin registrar y sus iconos, que son
        // ítems de verdad, se podrían coger.
        if (player.isConnected() && GUIListener.getActiveGUI(player) != this && DeviceMenu.inReach(player, device.pos)
                && !gone()) {
            open();
        }
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        Map<UtilRecipe, ItemStack> found = matching();
        page = Math.max(0, Math.min(page, (found.size() - 1) / PAGE));
        shown = found.keySet().stream().skip((long) page * PAGE).limit(PAGE).toList();
        Map<String, Integer> have = TableCrafter.count(player.getInventory().getStorageContents(), items);
        for (int i = 0; i < shown.size(); i++) {
            UtilRecipe r = shown.get(i);
            ItemStack icon = found.get(r);
            icon.lore(lore(r, have));
            setItem(i, icon); // sin skin.button: es contenido, y con menús dibujados lo haría invisible
        }
        // Flechas, energía y acceso no siempre salen o cambian: con fondo dibujado van visibles sobre un hueco
        if (page > 0) {
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        }
        List<Component> searchLore = new ArrayList<>();
        if (!query.isEmpty()) {
            // Como componente: lo que escribió el jugador no se interpreta como formato
            searchLore.add(lang.component("menu.table.search_current", "query", Component.text(query)));
        }
        searchLore.add(lang.component("menu.table.search_hint"));
        setItem(SEARCH, skin.button(new ItemBuilder(Material.COMPASS).setName(lang.component("menu.table.search"))
                .setLore(searchLore).build()));
        setItem(ENERGY, energyItem());
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        if ((page + 1) * PAGE < found.size()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        }
    }

    /** Las recetas que se enseñan, con su icono. Sin icono (su expansión se apagó) no se ofrece: no saldría nada. */
    private Map<UtilRecipe, ItemStack> matching() {
        Map<UtilRecipe, ItemStack> out = new LinkedHashMap<>();
        for (UtilRecipe r : recipes.get().forTable(device.type.tier())) {
            if (!r.allowed(player)) {
                continue;
            }
            String key = r.output().key();
            ItemStack icon = items.icon(r.output());
            if (!stacks.empty(icon) && RecipeRegistry.matches(query,
                    PlainTextComponentSerializer.plainText().serialize(name(stacks, icon, key)) + " " + names.apply(icon), key)) {
                out.put(r, icon);
            }
        }
        return out;
    }

    private List<Component> lore(UtilRecipe r, Map<String, Integer> have) {
        List<Component> out = new ArrayList<>();
        for (UtilRecipe.Part p : r.inputs()) {
            int n = have.getOrDefault(p.key(), 0);
            out.add(lang.component(n >= p.amount() ? "menu.table.have" : "menu.table.missing",
                    "item", name(stacks, items.icon(p), p.key()), "have", n, "need", p.amount()));
        }
        if (r.energy() > 0) {
            out.add(lang.component("menu.table.cost", "energy", UtilitiesItems.number(r.energy())));
        }
        out.add(lang.component("menu.table.hint"));
        return out;
    }

    /** El nombre de la pila; el vanilla va como traducción, así cada cliente lo ve en su idioma. */
    static Component name(Stacks stacks, ItemStack icon, String key) {
        if (PotionKeys.is(key)) {
            return PotionKeys.name(key);
        }
        if (stacks.empty(icon)) {
            return Component.text(key);
        }
        ItemMeta meta = icon.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return meta.displayName();
        }
        if (meta != null && meta.hasItemName()) {
            return meta.itemName();
        }
        return Component.translatable(icon.translationKey());
    }

    private ItemStack energyItem() {
        List<Component> lines = DeviceMenu.energyLines(lang, device); // vacía en la T1
        return new ItemBuilder(Material.REDSTONE)
                .setName(lines.isEmpty() ? lang.component("menu.table.no_energy") : lines.get(0))
                .setLore(lines.stream().skip(1).toList()).build();
    }

    @Override
    public void refreshEnergy() {
        if (device.type.energy() != null && !device.busy) {
            setItem(ENERGY, energyItem());
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone()) {
            return;
        }
        int slot = event.getRawSlot();
        // Exacto y no isLeftClick(), que también incluye el doble clic
        ClickType click = event.getClick();
        if (slot >= 0 && slot < shown.size()) {
            if (click == ClickType.LEFT || click == ClickType.SHIFT_LEFT) {
                craft(shown.get(slot), click == ClickType.LEFT ? 1 : BULK);
            }
            return;
        }
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        switch (slot) {
            case PREV -> turn(-1);
            case NEXT -> turn(1);
            case SEARCH -> {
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
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main, this::reopen).open();
                }
            }
            default -> { }
        }
    }

    /** {@link #build} recorta la página si no existe. */
    private void turn(int by) {
        page += by;
        build();
    }

    private void search(String text) {
        query = text;
        page = 0;
    }

    /** {@code seen} es la receta que se enseñó: si ya no es la misma o se negó, solo se redibuja. */
    private void craft(UtilRecipe seen, int max) {
        if (!seen.equals(recipes.get().byId(seen.id()).orElse(null)) || !seen.allowed(player)) {
            build();
            return;
        }
        // Leer, simular y aplicar van seguidos en el hilo principal: nada puede cambiar el inventario ni la energía
        // entre la foto y el resultado. No metas aquí eventos ni mensajes.
        PlayerInventory inv = player.getInventory();
        TableCrafter.Result result = TableCrafter.simulate(inv.getStorageContents(), seen, max,
                EnergySpec.stored(device), items, stacks);
        if (result.crafts() > 0) {
            inv.setStorageContents(result.after());
            if (seen.energy() > 0) {
                EnergySpec.setStored(device, result.energyLeft()); // lo marca sucio
            }
        } else {
            lang.send(player, "menu.table.stop." + result.stop().name().toLowerCase(Locale.ROOT));
        }
        build(); // también si no hizo nada: lo que enseñaba pudo quedarse viejo
    }
}
