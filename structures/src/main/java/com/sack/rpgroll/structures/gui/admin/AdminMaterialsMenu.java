package com.sack.rpgroll.structures.gui.admin;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.structures.StructuresPlugin;
import com.sack.rpgroll.structures.gui.StructuresMenus;
import com.sack.rpgroll.structures.material.ItemIdentity;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Materiales de una estructura en el editor de admin, de 28 en 28: clic izquierdo/derecho ±1, con shift ±16, Q los
 * quita; abajo, añadir el ítem de la mano. Se guarda en el YAML al momento ({@code any_of} y {@code optional} quedan).
 */
public final class AdminMaterialsMenu extends InventoryGUI {
    public static final int PAGE_SIZE = 28;
    public static final int INFO = 4;
    public static final List<Integer> CONTENT = StructuresMenus.grid(1, 4);
    public static final int ANTERIOR = 45;
    public static final int MANO = 47;
    public static final int VOLVER = 49;
    public static final int SIGUIENTE = 53;

    private final StructuresPlugin plugin;
    private final String id;
    private final File file;
    private int page;
    private List<Map<String, Object>> mats;

    public AdminMaterialsMenu(Player player, StructuresPlugin plugin, String id, int page) {
        super(player, StructuresMenus.adminTitle(plugin, StructuresMenus.ADMIN_MATERIALES, "admin-materials"), 54);
        this.plugin = plugin;
        this.id = id;
        this.file = AdminEditMenu.file(plugin, id);
        this.page = page;
        load();
    }

    // ---- lógica pura (con pruebas) ----

    /** Copia editable de {@code materials}, con cada entrada tal cual (claves en texto). */
    static List<Map<String, Object>> copy(List<Map<?, ?>> raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<?, ?> m : raw) {
            Map<String, Object> c = new LinkedHashMap<>();
            m.forEach((k, v) -> c.put(String.valueOf(k), v));
            out.add(c);
        }
        return out;
    }

    /** Suma {@code delta} a la cantidad de la entrada {@code i}; nunca baja de 1 (para quitarla está Q). */
    static void adjust(List<Map<String, Object>> mats, int i, int delta) {
        Map<String, Object> m = mats.get(i);
        int now = m.get("amount") instanceof Number n ? n.intValue() : 0;
        m.put("amount", Math.max(1, now + delta));
    }

    /** Uno más de {@code id}: suma a su entrada {@code item} si ya está; si no, la añade con 1. */
    static void addOne(List<Map<String, Object>> mats, String id) {
        for (int i = 0; i < mats.size(); i++) {
            Object item = mats.get(i).get("item");
            if (item != null && normalize(String.valueOf(item)).equals(id)) {
                adjust(mats, i, 1);
                return;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("item", id);
        m.put("amount", 1);
        mats.add(m);
    }

    /** Como el cargador: {@code oak_planks} es {@code minecraft:oak_planks}. */
    private static String normalize(String raw) {
        String s = raw.trim().toLowerCase(Locale.ROOT);
        return s.contains(":") ? s : "minecraft:" + s;
    }

    /** El primer id de la entrada ({@code item} o el primero de {@code any_of}); "" si no tiene. */
    private static String firstId(Map<String, Object> m) {
        if (m.get("any_of") instanceof List<?> l && !l.isEmpty()) {
            return normalize(String.valueOf(l.getFirst()));
        }
        return m.get("item") == null ? "" : normalize(String.valueOf(m.get("item")));
    }

    // ---- menú ----

    private void load() {
        mats = copy(YamlConfiguration.loadConfiguration(file).getMapList("materials"));
        page = Math.max(0, Math.min(page, StructuresMenus.pageCount(mats.size(), PAGE_SIZE) - 1));
    }

    @Override
    public void build() {
        StructuresMenus.ADMIN_MATERIALES.fill(inventory);
        var lang = plugin.lang();
        put(INFO, StructuresMenus.item(Material.CHEST, lang.component("admin.edit.info", "id", id),
                List.of(lang.component("admin.edit.materials", "amount", mats.size()))));
        List<Map<String, Object>> shown = StructuresMenus.pageOf(mats, page, PAGE_SIZE);
        for (int i = 0; i < shown.size(); i++) {
            Map<String, Object> m = shown.get(i);
            String first = firstId(m);
            List<Component> lore = new ArrayList<>();
            lore.add(lang.component("admin.edit.mat-amount", "amount", m.get("amount")));
            if (m.get("any_of") instanceof List<?> l && l.size() > 1) {
                lore.add(lang.component("admin.edit.mat-any", "items", String.join(", ",
                        l.subList(1, l.size()).stream().map(String::valueOf).toList())));
            }
            if (Boolean.TRUE.equals(m.get("optional"))) {
                lore.add(lang.component("admin.edit.mat-optional"));
            }
            lore.add(lang.component("admin.edit.mat-lore"));
            put(CONTENT.get(i), StructuresMenus.icon(plugin, first, StructuresMenus.materialName(plugin, first), lore));
        }
        if (page > 0) {
            put(ANTERIOR, StructuresMenus.item(Material.ARROW, lang.component("menu.previous"),
                    List.of(lang.component("menu.previous-lore"))));
        }
        if (page < StructuresMenus.pageCount(mats.size(), PAGE_SIZE) - 1) {
            put(SIGUIENTE, StructuresMenus.item(Material.ARROW, lang.component("menu.next"),
                    List.of(lang.component("menu.next-lore"))));
        }
        put(MANO, StructuresMenus.item(Material.HOPPER, lang.component("admin.edit.mat-hand"),
                List.of(lang.component("admin.edit.mat-hand-lore"))));
        put(VOLVER, StructuresMenus.item(Material.ARROW, lang.component("menu.back"),
                List.of(lang.component("menu.back-lore"))));
    }

    private void put(int slot, ItemStack item) {
        setItem(slot, StructuresMenus.ADMIN_MATERIALES.dress(slot, item));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!AdminEditMenu.allowed(player)) {
            return;
        }
        int slot = event.getRawSlot();
        ClickType click = event.getClick();
        int i = CONTENT.indexOf(slot) + page * PAGE_SIZE;
        if (CONTENT.contains(slot) && i < mats.size()) {
            if (click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
                mats.remove(i);
            } else if (AdminEditMenu.step(click, 16) != 0) {
                adjust(mats, i, AdminEditMenu.step(click, 16));
            } else {
                return;
            }
            saveAndRefresh();
        } else if (slot == MANO) {
            addFromHand();
        } else if (slot == ANTERIOR && page > 0) {
            page--;
            build();
        } else if (slot == SIGUIENTE && page < StructuresMenus.pageCount(mats.size(), PAGE_SIZE) - 1) {
            page++;
            build();
        } else if (slot == VOLVER) {
            new AdminEditMenu(player, plugin, id).open();
        }
    }

    /** Solo ítems vanilla: los de otros módulos no tienen forma fiable de volver a su id {@code tipo:id}. */
    private void addFromHand() {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.isEmpty()) {
            plugin.lang().send(player, "admin.edit.mat-empty-hand");
        } else if (ItemIdentity.of(hand).isPresent()) {
            plugin.lang().send(player, "admin.edit.mat-custom-hand");
        } else {
            addOne(mats, hand.getType().getKey().asString());
            saveAndRefresh();
        }
    }

    private void saveAndRefresh() {
        AdminEditMenu.save(plugin, player, file, "materials", mats);
        load();
        build();
    }
}
