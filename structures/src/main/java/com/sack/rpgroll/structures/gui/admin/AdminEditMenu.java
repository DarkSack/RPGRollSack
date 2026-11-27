package com.sack.rpgroll.structures.gui.admin;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.common.structure.BlockSources;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.structures.StructuresPlugin;
import com.sack.rpgroll.structures.command.StructuresAdminCommand;
import com.sack.rpgroll.structures.config.CategorySettings;
import com.sack.rpgroll.structures.config.WorkbenchSettings;
import com.sack.rpgroll.structures.editor.StructureWriter;
import com.sack.rpgroll.structures.gui.ConfirmMenu;
import com.sack.rpgroll.structures.gui.StructuresMenus;
import com.sack.rpgroll.structures.module.FarmModule;
import com.sack.rpgroll.structures.module.MobFarmModule;
import com.sack.rpgroll.structures.module.ParcelModule;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Editor de admin de una estructura ({@code structures/<id>.yml}): nombre (es/en/pt por chat), categoría, nivel,
 * materiales, modo, orden, módulo, tiempo, permiso, coste, Validar y Publicar. Cada cambio se guarda en el YAML al
 * momento; el catálogo se recarga al salir del editor. 6 filas.
 */
public final class AdminEditMenu extends InventoryGUI {
    public static final int INFO = 4;
    public static final int NOMBRE = 19;
    public static final int CATEGORIA = 20;
    public static final int NIVEL = 21;
    public static final int MATERIALES = 22;
    public static final int MODO = 23;
    public static final int ORDEN = 24;
    public static final int MODULO = 25;
    public static final int BLOQUES = 29;
    public static final int TICKS = 30;
    public static final int PERMISO = 31;
    public static final int COSTE = 32;
    public static final int VALIDAR = 47;
    public static final int VOLVER = 49;
    public static final int PUBLICAR = 51;

    static final List<String> ORDERS = List.of("bottom_up", "layers", "center_out");
    /** El ciclo solo cambia {@code module.type}; quitar el módulo es aparte (Q y confirmar). */
    static final List<String> MODULES = List.of(FarmModule.TYPE, MobFarmModule.TYPE, ParcelModule.TYPE);

    /** Admins con cambios guardados que el catálogo en uso aún no tiene, con el id de la estructura que tocaron. */
    private static final Map<UUID, String> PENDING = new ConcurrentHashMap<>();

    private final StructuresPlugin plugin;
    private final String id;
    private final File file;
    private YamlConfiguration y;

    public AdminEditMenu(Player player, StructuresPlugin plugin, String id) {
        super(player, StructuresMenus.adminTitle(plugin, StructuresMenus.ADMIN_EDITOR, "admin-edit"), 54);
        this.plugin = plugin;
        this.id = id;
        this.file = file(plugin, id);
        this.y = YamlConfiguration.loadConfiguration(file);
    }

    // ---- lógica pura (con pruebas) ----

    /** El valor siguiente ({@code step} 1) o anterior (-1) de la lista; uno que no está empieza por un extremo. */
    static <T> T cycle(List<T> values, T current, int step) {
        int i = values.indexOf(current);
        if (i < 0) {
            return step > 0 ? values.getFirst() : values.getLast();
        }
        return values.get(Math.floorMod(i + step, values.size()));
    }

    /** Izquierdo +1, derecho -1; con shift, ±{@code big}; el resto de clics, nada. */
    static int step(ClickType click, int big) {
        return switch (click) {
            case LEFT -> 1;
            case RIGHT -> -1;
            case SHIFT_LEFT -> big;
            case SHIFT_RIGHT -> -big;
            default -> 0;
        };
    }

    /** Idioma del nombre que cambia el clic: izquierdo es, derecho en, con shift pt. */
    static String nameLang(ClickType click) {
        return switch (click) {
            case LEFT -> "es";
            case RIGHT -> "en";
            case SHIFT_LEFT, SHIFT_RIGHT -> "pt";
            default -> null;
        };
    }

    /** Q (o Ctrl+Q) sobre «Módulo» pide quitarlo: borra la sección entera, así que pasa por confirmar. */
    static boolean removesModule(ClickType click) {
        return click == ClickType.DROP || click == ClickType.CONTROL_DROP;
    }

    /** El nivel {@code tier} admite la caja del esquemático (tal cual o girada, como el cargador). */
    static boolean fitsTier(WorkbenchSettings.Size box, int tier, Map<WorkbenchTier, WorkbenchSettings.Size> max) {
        return WorkbenchTier.ofLevel(tier).map(t -> StructureWriter.fits(box, max.get(t))).orElse(false);
    }

    /** Coste escrito en el chat (admite coma decimal); null si no es un número finito ≥ 0. */
    static Double money(String text) {
        try {
            double d = Double.parseDouble(text.trim().replace(',', '.'));
            return Double.isFinite(d) && d >= 0 ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- guardado y recarga ----

    static File file(StructuresPlugin plugin, String id) {
        return new File(plugin.getDataFolder(), "structures/" + id + ".yml");
    }

    /** Sigue con el permiso del editor; si se lo quitaron con el menú abierto, cierra. */
    static boolean allowed(Player p) {
        if (p.hasPermission(StructuresAdminCommand.PERM_CREATE)) {
            return true;
        }
        p.closeInventory();
        return false;
    }

    /** Guarda una clave al momento y deja el catálogo pendiente de recargar; si falla, avisa. */
    static void save(StructuresPlugin plugin, Player p, File file, String key, Object value) {
        try {
            StructureWriter.set(file, key, value);
            PENDING.put(p.getUniqueId(), file.getName().replaceFirst("\\.yml$", ""));
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "No se pudo guardar " + key + " en " + file.getName(), e);
            plugin.lang().send(p, "admin.editor.error");
        }
    }

    /**
     * Recarga el catálogo si {@code p} dejó cambios guardados. Si con ellos su estructura ya no carga (sale del
     * catálogo: obras con {@code deposit.error}, en construcción esperando), se lo dice con los problemas.
     */
    static void flush(StructuresPlugin plugin, Player p) {
        String id = PENDING.remove(p.getUniqueId());
        if (id != null) {
            StructuresAdminCommand.reportProblems(plugin.lang(), p, plugin.loadCatalog(), id, "admin.edit.unloaded");
        }
    }

    /** Al cerrar el editor (o salir a pedir un texto por chat) sin abrir otro menú del editor, recarga el catálogo. */
    public static Listener reloadOnClose(StructuresPlugin plugin) {
        return new Listener() {
            @EventHandler
            public void onClose(InventoryCloseEvent e) {
                if (!(e.getPlayer() instanceof Player p) || !PENDING.containsKey(p.getUniqueId())) {
                    return;
                }
                // Al pasar de un menú a otro se cierra el viejo: al tick siguiente ya se ve cuál quedó abierto.
                Bukkit.getScheduler().runTask(plugin, () -> {
                    InventoryGUI now = GUIListener.getActiveGUI(p);
                    if (!(now instanceof AdminEditMenu) && !(now instanceof AdminMaterialsMenu)) {
                        flush(plugin, p);
                    }
                });
            }
        };
    }

    private void set(String key, Object value) {
        save(plugin, player, file, key, value);
    }

    private void refresh() {
        y = YamlConfiguration.loadConfiguration(file);
        build();
    }

    // ---- menú ----

    @Override
    public void build() {
        StructuresMenus.ADMIN_EDITOR.fill(inventory);
        var lang = plugin.lang();
        boolean draft = y.getBoolean("draft", false);
        put(INFO, StructuresMenus.icon(plugin, y.getString("icon", ""), y.getString("icon-model", ""),
                lang.component("admin.edit.info", "id", id),
                List.of(lang.component(draft ? "admin.edit.state-draft" : "admin.edit.state-published"))));
        put(NOMBRE, button(Material.NAME_TAG, lang.component("admin.edit.name"),
                lang.component("admin.edit.name-value", "es", y.getString("name.es", ""), "en",
                        y.getString("name.en", ""), "pt", y.getString("name.pt", "")),
                lang.component("admin.edit.name-lore")));
        String category = y.getString("category", "");
        put(CATEGORIA, button(Material.BOOKSHELF, lang.component("admin.edit.category", "category", category),
                lang.component("admin.edit.cycle-lore")));
        int tier = y.getInt("tier", 1);
        put(NIVEL, button(Material.EXPERIENCE_BOTTLE, lang.component("admin.edit.tier", "tier",
                        WorkbenchTier.ofLevel(tier).map(t -> StructuresMenus.tierName(plugin, t))
                                .orElse(String.valueOf(tier))),
                lang.component("admin.edit.cycle-lore")));
        put(MATERIALES, button(Material.CHEST, lang.component("admin.edit.materials", "amount",
                y.getMapList("materials").size()), lang.component("admin.edit.materials-lore")));
        boolean instant = "instant".equalsIgnoreCase(y.getString("build.mode", ""));
        put(MODO, button(Material.CLOCK, lang.component("admin.edit.mode", "mode",
                lang.raw(instant ? "admin.edit.mode-instant" : "admin.edit.mode-progressive")),
                lang.component("admin.edit.toggle-lore")));
        String order = y.getString("build.order", "bottom_up").toLowerCase(Locale.ROOT);
        put(ORDEN, button(Material.LADDER, lang.component("admin.edit.order", "order",
                ORDERS.contains(order) ? lang.raw("admin.edit.order-" + order) : order),
                lang.component("admin.edit.cycle-lore")));
        String module = y.getString("module.type", "").toLowerCase(Locale.ROOT);
        put(MODULO, button(Material.COMPARATOR, lang.component("admin.edit.module", "module",
                module.isEmpty() ? lang.raw("admin.edit.module-none") : module),
                lang.component("admin.edit.cycle-lore"), lang.component("admin.edit.module-lore")));
        put(BLOQUES, button(Material.BRICKS, lang.component("admin.edit.blocks", "value",
                y.getInt("build.blocks-per-cycle", 16)), lang.component("admin.edit.step-lore")));
        put(TICKS, button(Material.REPEATER, lang.component("admin.edit.ticks", "value",
                y.getInt("build.ticks-per-cycle", 20)), lang.component("admin.edit.step-lore")));
        String perm = y.getString("permission", "");
        put(PERMISO, button(Material.TRIPWIRE_HOOK, lang.component("admin.edit.permission", "permission",
                perm.isBlank() ? "rpgrollstructures.build." + id : perm), lang.component("admin.edit.permission-lore")));
        put(COSTE, button(Material.GOLD_INGOT, lang.component("admin.edit.money", "money",
                y.getDouble("money", 0)), lang.component("admin.edit.money-lore")));
        put(VALIDAR, button(Material.WRITABLE_BOOK, lang.component("admin.edit.validate"),
                lang.component("admin.edit.validate-lore")));
        put(PUBLICAR, button(draft ? Material.LIME_DYE : Material.GRAY_DYE, lang.component("admin.edit.publish"),
                lang.component(draft ? "admin.edit.publish-lore" : "admin.edit.published-lore")));
        put(VOLVER, button(Material.ARROW, lang.component("menu.back"), lang.component("menu.back-lore")));
    }

    private static ItemStack button(Material icon, Component name, Component... lore) {
        return StructuresMenus.item(icon, name, List.of(lore));
    }

    private void put(int slot, ItemStack item) {
        setItem(slot, StructuresMenus.ADMIN_EDITOR.dress(slot, item));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!allowed(player)) {
            return;
        }
        ClickType click = event.getClick();
        int dir = Integer.signum(step(click, 1));
        switch (event.getRawSlot()) {
            case NOMBRE -> {
                String lang = nameLang(click);
                if (lang != null) {
                    ask("admin.edit.name-prompt", t -> {
                        if (!t.isEmpty()) {
                            set("name." + lang, t);
                        }
                    }, "lang", lang);
                }
            }
            case CATEGORIA -> {
                List<String> ids = plugin.categories().categories().stream().map(CategorySettings.Category::id)
                        .toList();
                if (dir != 0 && !ids.isEmpty()) {
                    set("category", cycle(ids, y.getString("category", "").toLowerCase(Locale.ROOT), dir));
                }
            }
            case NIVEL -> {
                if (dir != 0) {
                    tier(cycle(List.of(1, 2, 3), y.getInt("tier", 1), dir));
                }
            }
            case MATERIALES -> new AdminMaterialsMenu(player, plugin, id, 0).open();
            case MODO -> {
                if (dir != 0) { // doble clic, Q o una tecla numérica no lo cambian (ni dos veces de vuelta)
                    set("build.mode",
                            "instant".equalsIgnoreCase(y.getString("build.mode", "")) ? "progressive" : "instant");
                }
            }
            case ORDEN -> {
                if (dir != 0) {
                    set("build.order", cycle(ORDERS, y.getString("build.order", "bottom_up")
                            .toLowerCase(Locale.ROOT), dir));
                }
            }
            case MODULO -> {
                String module = y.getString("module.type", "").toLowerCase(Locale.ROOT);
                if (removesModule(click) && y.contains("module")) {
                    confirmRemoveModule(module);
                    return;
                } else if (dir != 0) {
                    set("module.type", cycle(MODULES, module, dir)); // el resto de la sección se queda
                }
            }
            case BLOQUES -> number("build.blocks-per-cycle", 16, step(click, 10));
            case TICKS -> number("build.ticks-per-cycle", 20, step(click, 10));
            case PERMISO -> {
                if (click.isRightClick()) {
                    set("permission", null);
                } else {
                    ask("admin.edit.permission-prompt", t -> {
                        if (t.isEmpty() || t.chars().anyMatch(Character::isWhitespace)) {
                            plugin.lang().send(player, "admin.edit.bad-permission", "value", t);
                        } else {
                            set("permission", t);
                        }
                    });
                }
            }
            case COSTE -> {
                if (click.isRightClick()) {
                    set("money", null);
                } else {
                    ask("admin.edit.money-prompt", t -> {
                        Double m = money(t);
                        if (m == null) {
                            plugin.lang().send(player, "admin.edit.bad-number", "value", t);
                        } else {
                            set("money", m);
                        }
                    });
                }
            }
            case VALIDAR -> validate();
            case PUBLICAR -> {
                try {
                    StructuresAdminCommand.publish(plugin, player, id);
                } catch (IOException | RuntimeException e) {
                    plugin.getLogger().log(Level.SEVERE, "Falló publicar " + id + " desde el editor", e);
                    plugin.lang().send(player, "admin.editor.error");
                }
            }
            case VOLVER -> {
                flush(plugin, player);
                new AdminListMenu(player, plugin, 0).open();
                return;
            }
            default -> {
                return;
            }
        }
        if (StructuresMenus.isOpen(player, inventory)) {
            refresh();
        }
    }

    /** Quitar el módulo borra su configuración entera: solo tras confirmar; los dos botones vuelven al editor. */
    private void confirmRemoveModule(String module) {
        var lang = plugin.lang();
        ItemStack info = StructuresMenus.item(Material.COMPARATOR, lang.component("admin.edit.module-remove",
                "module", module.isEmpty() ? "?" : module), List.of(lang.component("admin.edit.module-remove-lore")));
        new ConfirmMenu(player, plugin, WorkbenchTier.CONSTRUCTOR, info, () -> {
            if (allowed(player)) {
                set("module", null);
                new AdminEditMenu(player, plugin, id).open();
            }
        }, () -> new AdminEditMenu(player, plugin, id).open()).open();
    }

    /**
     * Cambia el nivel solo si su caja admite el esquemático; si no, se queda y se avisa (un nivel que no lo admite
     * sacaría la estructura del catálogo al salir). Un esquemático que no se puede leer no frena el cambio: Validar
     * y la recarga lo cuentan.
     */
    private void tier(int next) {
        WorkbenchSettings.Size box = null;
        try {
            var src = BlockSources.read(new File(plugin.getDataFolder(), "schematics/" + y.getString("schematic", "")));
            box = new WorkbenchSettings.Size(src.width(), src.height(), src.length());
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.FINE, "No se pudo leer el esquemático de " + id, e);
        }
        Map<WorkbenchTier, WorkbenchSettings.Size> max = plugin.maxSizes();
        if (box != null && !fitsTier(box, next, max)) {
            WorkbenchSettings.Size m = WorkbenchTier.ofLevel(next).map(max::get).orElse(null);
            plugin.lang().send(player, "admin.edit.tier-too-small", "tier", next, "size", size(box),
                    "max", m == null ? "-" : size(m));
            return;
        }
        set("tier", next);
    }

    private static String size(WorkbenchSettings.Size s) {
        return s.width() + "×" + s.height() + "×" + s.length();
    }

    /** Bloques o ticks por ciclo: nunca por debajo de 1. */
    private void number(String key, int def, int delta) {
        if (delta != 0) {
            set(key, Math.max(1, y.getInt(key, def) + delta));
        }
    }

    /** Lista los problemas de su archivo con todo el catálogo, o dice que no tiene. */
    private void validate() {
        try {
            if (StructuresAdminCommand.reportProblems(plugin.lang(), player, plugin.scanCatalog(), id,
                    "admin.edit.problems")) {
                plugin.lang().send(player, "admin.edit.valid", "id", id);
            }
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Falló validar " + id + " desde el editor", e);
            plugin.lang().send(player, "admin.validate.error");
        }
    }

    /** Cierra, pide un texto por chat (con la palabra de cancelar del módulo) y vuelve a abrir el editor. */
    private void ask(String key, Consumer<String> answer, Object... pairs) {
        close();
        plugin.prompts().promptKey(player, key, text -> {
            if (allowed(player)) {
                answer.accept(text.trim());
                new AdminEditMenu(player, plugin, id).open();
            }
        }, pairs);
    }
}
