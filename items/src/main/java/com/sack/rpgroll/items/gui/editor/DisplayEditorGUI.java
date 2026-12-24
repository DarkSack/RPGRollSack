package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;
import com.sack.rpgroll.items.gui.MenuPrompts;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.gui.ItemMaterialTraits;
import com.sack.rpgroll.items.gui.MaterialPickerGUI;
import com.sack.rpgroll.items.gui.RarityPickerGUI;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor de apariencia: material, nombre, lore, rareza, brillo, custom
 * model data y flags de ítem. Color de cuero/poción, textura de cabeza y
 * trim de armadura viven en {@link MaterialExtrasEditorGUI}, accesible
 * solo si el material actual admite al menos uno de esos tres.
 */
public class DisplayEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "apariencia";
    public static final int SIZE = 54;
    public static final int PREVIEW_SLOT = 4;

    public static final int MATERIAL_SLOT = 10;
    public static final int RENAME_SLOT = 11;
    public static final int LORE_SLOT = 12;
    public static final int CMD_SLOT = 13;
    public static final int RARITY_SLOT = 14;
    public static final int GLOW_SLOT = 15;
    public static final int UNBREAKABLE_SLOT = 16;

    public static final int MATERIAL_EXTRAS_SLOT = 22;

    public static final int FLAGS_LABEL_SLOT = 27;
    public static final int FLAGS_START_SLOT = 28;
    private static final String[] TOGGLEABLE_FLAGS = {
            "HIDE_ENCHANTS", "HIDE_ATTRIBUTES", "HIDE_UNBREAKABLE", "HIDE_DYE",
            "HIDE_ARMOR_TRIM", "HIDE_STORED_ENCHANTS", "HIDE_ADDITIONAL_TOOLTIP", "HIDE_DESTROYS"
    };

    public static final int BACK_SLOT = 49;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;

    public DisplayEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.display.title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        // Fila de "extras de material" (18-26) y fila de control (36-53, salvo
        // Volver) usan un vidrio distinto al filler gris de contenido — marca a
        // simple vista qué es una sección propia y qué es navegación.
        for (int slot = 18; slot <= 26; slot++) {
            setItem(slot, ItemMenus.pane(Material.ORANGE_STAINED_GLASS_PANE, Component.text(" ")));
        }
        for (int slot = 36; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        setItem(PREVIEW_SLOT, session.preview());

        setItem(MATERIAL_SLOT, new ItemBuilder(session.material)
                .setName(lang.component("editor.display.material_label", "material", session.material.name()))
                .setLore(lang.component("editor.display.click_to_choose"))
                .build());

        setItem(RENAME_SLOT, ItemMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("editor.display.rename"))
                .setLore(lang.component("editor.display.current", "value", session.displayName))
                .build()));

        setItem(LORE_SLOT, ItemMenus.button(new ItemBuilder(Material.WRITABLE_BOOK)
                .setName(lang.component("editor.display.edit_lore"))
                .setLore(loreSummary())
                .build()));

        setItem(CMD_SLOT, ItemMenus.button(new ItemBuilder(Material.PAPER)
                .setName(lang.component("editor.display.cmd_label"))
                .setLore(ComponentUtils.parseWithDefault(session.customModelData == null ? lang.raw("editor.display.cmd_undefined")
                        : String.valueOf(session.customModelData), NamedTextColor.GRAY),
                        lang.component("editor.display.cmd_hint"))
                .build()));

        setItem(RARITY_SLOT, ItemMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(lang.component("editor.display.rarity_label", "rarity", session.rarityId))
                .setLore(lang.component("editor.display.click_to_choose"))
                .build()));

        setItem(GLOW_SLOT, ItemMenus.button(new ItemBuilder(glowMaterial())
                .setName(lang.component("editor.display.glow_label", "value", glowLabel()))
                .setLore(lang.component("editor.display.glow_hint"))
                .build()));

        setItem(UNBREAKABLE_SLOT, ItemMenus.button(new ItemBuilder(session.unbreakable
                ? Material.NETHERITE_INGOT : Material.IRON_INGOT)
                .setName(lang.component("editor.display.unbreakable_label",
                        "value", session.unbreakable ? lang.raw("editor.common.yes") : lang.raw("editor.common.no")))
                .build()));

        boolean hasExtras = ItemMaterialTraits.hasAnyMaterialExtras(session.material);

        setItem(MATERIAL_EXTRAS_SLOT, ItemMenus.button(new ItemBuilder(hasExtras ? Material.CHEST : Material.BARRIER)
                .setName(lang.component("editor.display.material_extras")
                        .color(hasExtras ? NamedTextColor.YELLOW : NamedTextColor.GRAY))
                .setLore(hasExtras
                        ? lang.component("editor.display.material_extras_desc")
                        : lang.component("editor.display.material_extras_unsupported",
                                "material", session.material.name()))
                .build()));

        setItem(FLAGS_LABEL_SLOT, ItemMenus.button(new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE)
                .setName(lang.component("editor.display.flags_label"))
                .setLore(lang.component("editor.display.flags_desc"))
                .build()));

        for (int i = 0; i < TOGGLEABLE_FLAGS.length; i++) {

            String flag = TOGGLEABLE_FLAGS[i];
            boolean active = session.flags.contains(flag);

            setItem(FLAGS_START_SLOT + i, ItemMenus.lamp(new ItemBuilder(active ? Material.LIME_DYE : Material.GRAY_DYE)
                    .setName(Component.text(flag, active ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                    .build(), active));
        }

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    private List<Component> loreSummary() {

        List<Component> lore = new ArrayList<>();

        if (session.lore.isEmpty()) {
            lore.add(lang.component("editor.display.no_lore"));
        } else {
            for (String line : session.lore) {
                lore.add(Component.text(line, NamedTextColor.GRAY));
            }
        }

        lore.add(lang.component("editor.display.lore_click_replace"));
        lore.add(lang.component("editor.common.clear_hint"));

        return lore;
    }

    private Material glowMaterial() {
        if (session.glowOverride == null) {
            return Material.GLOWSTONE;
        }
        return session.glowOverride ? Material.GLOWSTONE_DUST : Material.GUNPOWDER;
    }

    private String glowLabel() {
        if (session.glowOverride == null) {
            return lang.raw("editor.display.glow_inherit");
        }
        return session.glowOverride ? lang.raw("editor.common.yes") : lang.raw("editor.common.no");
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        switch (event.getSlot()) {
            case MATERIAL_SLOT -> openMaterialPicker();
            case RENAME_SLOT -> promptRename();
            case LORE_SLOT -> promptLore(event);
            case CMD_SLOT -> handleCustomModelData(event);
            case RARITY_SLOT -> openRarityPicker();
            case GLOW_SLOT -> cycleGlow();
            case UNBREAKABLE_SLOT -> {
                session.unbreakable = !session.unbreakable;
                build();
            }
            case MATERIAL_EXTRAS_SLOT -> openMaterialExtras();
            case BACK_SLOT -> onBack.run();
            default -> handleFlagClick(event.getSlot());
        }
    }

    private void handleFlagClick(int slot) {

        int index = slot - FLAGS_START_SLOT;
        if (index < 0 || index >= TOGGLEABLE_FLAGS.length) {
            return;
        }

        String flag = TOGGLEABLE_FLAGS[index];

        if (!session.flags.remove(flag)) {
            session.flags.add(flag);
        }

        build();
    }

    private void openMaterialPicker() {
        new MaterialPickerGUI(player, session.chatPromptManager, material -> {
            session.material = material;
            open();
        }, this::open).open();
    }

    private void openRarityPicker() {
        new RarityPickerGUI(player, session.rarityManager, lang, rarityId -> {
            session.rarityId = rarityId;
            open();
        }, this::open).open();
    }

    private void promptRename() {
        session.chatPromptManager.prompt(player, lang.raw("editor.display.prompt_rename"), value -> {
            session.displayName = value;
            build();
        });
    }

    private void promptLore(InventoryClickEvent event) {
        MenuPrompts.askOrClear(event, session.chatPromptManager, "editor.display.prompt_lore", value -> {
            session.lore = value.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(value.split("\\|")));
            build();
        });
    }

    private void handleCustomModelData(InventoryClickEvent event) {
        MenuPrompts.askOrClear(event, session.chatPromptManager, "editor.display.prompt_cmd",
                value -> ChatFormats.read(player, lang, value, line -> line.isEmpty() ? null : ChatFormats.whole(line),
                        data -> {
                            session.customModelData = data;
                            build();
                        }));
    }

    private void cycleGlow() {

        if (session.glowOverride == null) {
            session.glowOverride = true;
        } else if (session.glowOverride) {
            session.glowOverride = false;
        } else {
            session.glowOverride = null;
        }

        build();
    }

    private void openMaterialExtras() {

        if (!ItemMaterialTraits.hasAnyMaterialExtras(session.material)) {
            lang.send(player, "editor.display.material_extras_error", "material", session.material.name());
            return;
        }

        new MaterialExtrasEditorGUI(player, session, this::open).open();
    }

}
