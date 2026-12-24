package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobCategory;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.Strip;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Editor de identidad: nombre, categoría, nivel, rareza, color, tags y descripción. */
public class IdentityEditorGUI extends EditorMenu {

    static final String BACKGROUND = "identidad";
    static final int SIZE = 36;

    static final int NAME_SLOT = 10;
    static final int NAME_COLOR_SLOT = 11;
    static final int CATEGORY_SLOT = 12;
    static final int LEVEL_SLOT = 13;
    static final int RARITY_SLOT = 14;
    static final int DESCRIPTION_SLOT = 15;
    static final int ADD_TAG_SLOT = 26;
    static final int BACK_SLOT = 31;

    private final MobEditorSession session;
    private final Strip tags = new Strip(18, 8);

    public IdentityEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.identity.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {

        button(NAME_SLOT, Material.NAME_TAG, lang.component("gui.identity.name_label", "name", session.displayName),
                lang.component("gui.identity.name_hint"));

        button(NAME_COLOR_SLOT, Material.WHITE_DYE, lang.component("gui.identity.color_label", "value",
                session.nameColor != null ? session.nameColor : lang.raw("gui.identity.color_default")),
                lang.component("gui.identity.color_hint1"), lang.component("gui.identity.color_hint2"));

        button(CATEGORY_SLOT, Material.ARMOR_STAND, lang.component("gui.identity.category_label", "value",
                session.category), lang.component("gui.common.click_next"));

        button(LEVEL_SLOT, Material.EXPERIENCE_BOTTLE, lang.component("gui.identity.level_label", "value",
                session.level), lang.component("gui.common.click_plus1_10"),
                lang.component("gui.common.click_minus1_10"));

        button(RARITY_SLOT, Material.NETHER_STAR, lang.component("gui.identity.rarity_label", "value",
                session.rarityId), lang.component("gui.identity.rarity_hint"));

        button(DESCRIPTION_SLOT, Material.BOOK, lang.component("gui.identity.description_label"),
                session.description.isBlank() ? lang.component("gui.identity.description_empty")
                        : Component.text(session.description, NamedTextColor.GRAY),
                lang.component("gui.common.click_write_shift_remove"));

        drawStrip(tags, session.tags.size(), i -> item(Material.PAPER,
                Component.text(session.tags.get(i), NamedTextColor.AQUA),
                lang.component("gui.common.shift_remove_dark")));

        button(ADD_TAG_SLOT, Material.EMERALD, lang.component("gui.identity.add_tag"));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        if (slot == NAME_SLOT) {
            ask("gui.common.prompt_new_name", ChatFormats::text, value -> session.displayName = value);
        } else if (slot == NAME_COLOR_SLOT) {
            askOrClear(event, "gui.identity.prompt_color", ChatFormats.orNull(ChatFormats::color), value -> {
                session.nameColor = value;
                build();
            });
        } else if (slot == CATEGORY_SLOT) {
            MobCategory[] values = MobCategory.values();
            session.category = values[(session.category.ordinal() + 1) % values.length];
            build();
        } else if (slot == LEVEL_SLOT) {
            session.level = Math.max(1, session.level + (int) delta(event.getClick(), 1, 10));
            build();
        } else if (slot == RARITY_SLOT) {
            ask("gui.identity.prompt_rarity", line -> ChatFormats.text(line).toLowerCase(Locale.ROOT),
                    value -> session.rarityId = value);
        } else if (slot == DESCRIPTION_SLOT) {
            askOrClear(event, "gui.identity.prompt_description", String::trim, value -> {
                session.description = value;
                build();
            });
        } else if (slot == ADD_TAG_SLOT) {
            ask("gui.identity.prompt_tag", ChatFormats::text, value -> {
                List<String> updated = new ArrayList<>(session.tags);
                updated.add(value);
                session.tags = updated;
            });
        } else {
            clickStrip(event, tags, session.tags.size(), index -> session.tags.remove(index));
        }
    }

}
