package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;
import com.sack.rpgroll.items.gui.MenuPrompts;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.gui.ItemMaterialTraits;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import java.util.Locale;

/**
 * Campos que solo tienen sentido para ciertos materiales: color de cuero/
 * poción, textura de cabeza y trim de armadura. Cada botón solo se dibuja
 * si {@link ItemMaterialTraits} confirma que el material actual del ítem
 * realmente lo soporta — así nunca aparece "textura de cabeza" al editar
 * una espada. Se abre desde {@link DisplayEditorGUI}, que ya filtra si
 * mostrar el botón de entrada según {@link ItemMaterialTraits#hasAnyMaterialExtras}.
 */
public class MaterialExtrasEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "extras_material";
    public static final int SIZE = 27;
    public static final int PREVIEW_SLOT = 4;

    public static final int COLOR_SLOT = 11;
    public static final int SKULL_SLOT = 13;
    public static final int TRIM_SLOT = 15;

    public static final int BACK_SLOT = 22;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public MaterialExtrasEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND,
                session.chatPromptManager.lang().component("editor.material_extras.title", "id",
                session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    private boolean showColor() {
        return ItemMaterialTraits.supportsDyeColor(session.material);
    }

    private boolean showSkull() {
        return ItemMaterialTraits.supportsSkullTexture(session.material);
    }

    private boolean showTrim() {
        return ItemMaterialTraits.supportsArmorTrim(session.material);
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        setItem(PREVIEW_SLOT, session.preview());

        if (showColor()) {
            setItem(COLOR_SLOT, ItemMenus.drawn(new ItemBuilder(Material.LEATHER_CHESTPLATE)
                    .setName(lang.component("editor.material_extras.color_label"))
                    .setLore(ComponentUtils.parseWithDefault(session.dyeColor == null ? lang.raw("editor.rules.undefined") : session.dyeColor, NamedTextColor.GRAY),
                            lang.component("editor.material_extras.color_click"),
                            lang.component("editor.common.clear_hint"))
                    .build(), "color"));
        }

        if (showSkull()) {
            setItem(SKULL_SLOT, ItemMenus.drawn(new ItemBuilder(Material.PLAYER_HEAD)
                    .setName(lang.component("editor.material_extras.skull_label"))
                    .setLore(ComponentUtils.parseWithDefault(session.skullTexture == null ? lang.raw("editor.rules.undefined")
                                    : lang.raw("editor.material_extras.skull_defined"), NamedTextColor.GRAY),
                            lang.component("editor.material_extras.skull_click"),
                            lang.component("editor.common.clear_hint"))
                    .build(), "cabeza"));
        }

        if (showTrim()) {
            setItem(TRIM_SLOT, ItemMenus.drawn(new ItemBuilder(Material.IRON_CHESTPLATE)
                    .setName(lang.component("editor.material_extras.trim_label"))
                    .setLore(session.trim == null
                            ? ComponentUtils.parseWithDefault(lang.raw("editor.rules.undefined"), NamedTextColor.GRAY)
                            : Component.text(session.trim.material() + " / " + session.trim.pattern(),
                                    NamedTextColor.GRAY),
                            lang.component("editor.common.clear_hint"))
                    .build(), "adorno"));
        }

        if (!showColor() && !showSkull() && !showTrim()) {
            setItem(13, new ItemBuilder(Material.BARRIER)
                    .setName(lang.component("editor.material_extras.no_extras", "material", session.material.name()))
                    .setLore(lang.component("editor.material_extras.no_extras_desc"))
                    .build());
        }

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == COLOR_SLOT && showColor()) {
            promptColor(event);
            return;
        }

        if (slot == SKULL_SLOT && showSkull()) {
            promptSkullTexture(event);
            return;
        }

        if (slot == TRIM_SLOT && showTrim()) {
            promptTrim(event);
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptColor(InventoryClickEvent event) {
        MenuPrompts.askOrClear(event, session.chatPromptManager, "editor.material_extras.prompt_color",
                value -> ChatFormats.read(player, lang, value, ChatFormats::color, color -> {
                    session.dyeColor = color;
                    build();
                }));
    }

    private void promptSkullTexture(InventoryClickEvent event) {
        MenuPrompts.askOrClear(event, session.chatPromptManager, "editor.material_extras.prompt_skull",
                value -> ChatFormats.read(player, lang, value, ChatFormats::texture, texture -> {
                    session.skullTexture = texture;
                    build();
                }));
    }

    private void promptTrim(InventoryClickEvent event) {
        MenuPrompts.askOrClear(event, session.chatPromptManager, "editor.material_extras.prompt_trim",
                value -> ChatFormats.read(player, lang, value, line -> ChatFormats.trim(line,
                        id -> isIn(Registry.TRIM_MATERIAL, id), id -> isIn(Registry.TRIM_PATTERN, id)), trim -> {
                            session.trim = trim;
                            build();
                        }));
    }

    private static boolean isIn(Registry<?> registry, String id) {
        NamespacedKey key = NamespacedKey.fromString(id.toLowerCase(Locale.ROOT));
        return key != null && registry.get(key) != null;
    }
}
