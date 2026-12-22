package com.sack.rpgroll.gui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Menús dibujados de un módulo: el prefijo del paquete de recursos donde están sus fondos y sus
 * modelos (por ejemplo {@code sackito:menus}). Con prefijo, el menú {@code id} usa la fuente
 * {@code <prefijo>/<id>} como fondo y los botones ya dibujados llevan el modelo
 * {@code <prefijo>/invisible}. Sin prefijo (de fábrica), los menús se ven como siempre.
 * <p>
 * Cada módulo lee {@code menus.pack} de su config y lo registra con {@link #register} al arrancar y al
 * recargar; sus menús lo piden con {@link #get}.
 *
 * @param jar el paquete viaja en el jar del módulo y lo sirve SackResourcePack ({@code menus.pack: auto}):
 *            {@link InventoryGUI} lo dibuja solo a quien lo tiene cargado
 */
public record MenuSkin(String pack, boolean jar) {

    public static final MenuSkin OFF = new MenuSkin("", false);

    private static final String INVISIBLE = "invisible";
    private static final Map<String, MenuSkin> SKINS = new ConcurrentHashMap<>();
    private static volatile Built built = new Built(null, 0, Set.of());

    public MenuSkin {
        pack = pack == null ? "" : pack.trim().toLowerCase(Locale.ROOT);
    }

    /** Lee {@code pack} de la sección {@code menus} de una config (null = sin menús dibujados). */
    public static MenuSkin from(ConfigurationSection menus) {
        return of(menus == null ? null : menus.getString("pack", ""));
    }

    public static MenuSkin of(String pack) {
        return of(pack, false);
    }

    /**
     * El skin de un módulo que trae sus fondos en el jar. {@code auto} es {@code jarPack}, apagado si SackResourcePack
     * no lo registró ({@code served}); cualquier otro valor se usa tal cual, y siempre.
     */
    public static MenuSkin of(String configured, String jarPack, boolean served) {
        if (configured == null || !configured.trim().equalsIgnoreCase("auto")) {
            return of(configured);
        }
        return served ? of(jarPack, true) : OFF;
    }

    private static MenuSkin of(String pack, boolean jar) {
        MenuSkin skin = new MenuSkin(pack, jar);
        return skin.drawn() ? skin : OFF;
    }

    /** Guarda el skin de un módulo ({@code core}, {@code economy}, {@code pass}, {@code recipes}...). */
    public static void register(String module, MenuSkin skin) {
        SKINS.put(module, skin == null ? OFF : skin);
    }

    /** El skin del módulo, o {@link #OFF} si no registró ninguno. */
    public static MenuSkin get(String module) {
        return SKINS.getOrDefault(module, OFF);
    }

    /**
     * El skin que dibuja {@code title}, si es el de un jar y a {@code player} le falta su paquete: vería «▯» en el
     * título y cuadros morados en los botones. Null si lo ve bien.
     */
    static MenuSkin missing(Player player, Component title) {
        Key font = MenuBackground.font(title);
        if (font == null) {
            return null;
        }
        for (MenuSkin skin : SKINS.values()) {
            if (skin.jar && font.asString().startsWith(skin.pack + "/")) {
                return loaded(player, font) ? null : skin;
            }
        }
        return null;
    }

    /** Aceptó el paquete, y el que construyó SackResourcePack ya trae el fondo: hasta el primer /srp publish, no. */
    private static boolean loaded(Player player, Key font) {
        Plugin srp = Bukkit.getPluginManager().getPlugin("SackResourcePack");
        return srp != null && srp.isEnabled() && player.hasResourcePack()
                && builtFonts(new File(srp.getDataFolder(), "build/resourcepack.zip"))
                        .contains("assets/" + font.namespace() + "/font/" + font.value() + ".json");
    }

    /** Las fuentes del zip, que se relee solo si cambió. build/merged no vale: se escribe mucho antes que el zip. */
    private static Set<String> builtFonts(File zip) {
        Built last = built;
        if (!zip.equals(last.zip) || zip.lastModified() != last.modified) {
            long modified = zip.lastModified();
            Set<String> fonts = Set.of();
            try (ZipFile file = new ZipFile(zip)) {
                fonts = file.stream().map(ZipEntry::getName).filter(name -> name.contains("/font/"))
                        .collect(Collectors.toUnmodifiableSet());
            } catch (IOException e) {
                // Sin zip todavía: nadie tiene los fondos.
            }
            last = new Built(zip, modified, fonts);
            built = last;
        }
        return last.fonts;
    }

    private record Built(File zip, long modified, Set<String> fonts) {
    }

    /** El ítem sin el modelo de este paquete: se ve el de su material. */
    ItemStack plain(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (meta == null || !meta.hasItemModel()
                || !pack.startsWith(meta.getItemModel().getNamespace() + ":")) {
            return item;
        }
        ItemStack copy = item.clone();
        meta.setItemModel(null);
        copy.setItemMeta(meta);
        return copy;
    }

    public boolean drawn() {
        return !pack.isEmpty() && Key.parseable(pack);
    }

    /** Clave de la fuente del fondo {@code id}, o "" sin menús dibujados. */
    public String background(String id) {
        return drawn() ? pack + "/" + id : "";
    }

    /** Modelo del relleno y de los botones dibujados, o null sin menús dibujados. */
    public String fillerModel() {
        return drawn() ? pack + "/" + INVISIBLE : null;
    }

    /** El título con el fondo {@code id} delante, o el mismo título sin menús dibujados. */
    public Component title(String id, Component title) {
        return MenuBackground.title(background(id), title);
    }

    /** Botón cuyo dibujo ya está en el fondo: invisible con fondo (con su nombre y lore), igual sin él. */
    public ItemStack button(ItemStack item) {
        if (!drawn() || item == null) {
            return item;
        }
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(fillerModel()));
        copy.setItemMeta(meta);
        return copy;
    }

    /** Relleno: invisible y sin recuadro de nombre con fondo, {@code plain} sin él. */
    public ItemStack filler(ItemStack plain) {
        if (!drawn()) {
            return plain;
        }
        // El del jar conserva su material, que es el que se ve sin el paquete.
        ItemStack item = jar ? plain.clone() : ItemStack.of(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(fillerModel()));
        meta.setHideTooltip(true);
        item.setItemMeta(meta);
        return item;
    }
}
