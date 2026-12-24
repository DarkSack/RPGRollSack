package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobBossBarDef;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.MobMenus;

import net.kyori.adventure.bossbar.BossBar;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

/** Editor de la bossbar: habilitada, color, estilo y título. */
public class BossBarEditorGUI extends EditorMenu {

    static final String BACKGROUND = "barra_jefe";
    static final int SIZE = 27;

    static final int ENABLED_SLOT = 10;
    static final int COLOR_SLOT = 11;
    static final int STYLE_SLOT = 12;
    static final int TITLE_SLOT = 13;
    static final int BACK_SLOT = 22;

    private final MobEditorSession session;

    public BossBarEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.bossbar.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {

        MobBossBarDef bossBar = session.bossBar;

        setItem(ENABLED_SLOT, MobMenus.lamp(item(bossBar.enabled() ? Material.DRAGON_HEAD : Material.SKELETON_SKULL,
                lang.component("gui.bossbar.enabled_label", "value", bossBar.enabled()),
                lang.component("gui.common.click_toggle")), "barra", bossBar.enabled()));

        // El tinte del color de la barra: por eso es un hueco y no va en el fondo.
        Material dye = Material.getMaterial(bossBar.color().toUpperCase(Locale.ROOT) + "_DYE");
        setItem(COLOR_SLOT, item(dye == null ? Material.RED_DYE : dye,
                lang.component("gui.bossbar.color_label", "value", bossBar.color()),
                lang.component("gui.common.click_next")));

        button(STYLE_SLOT, Material.STRING, lang.component("gui.bossbar.style_label", "value", bossBar.style()),
                lang.component("gui.common.click_next"));

        button(TITLE_SLOT, Material.NAME_TAG, lang.component("gui.bossbar.title_label", "value",
                bossBar.title() != null ? bossBar.title() : lang.raw("gui.bossbar.title_default")),
                lang.component("gui.common.click_write_shift_remove"));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        MobBossBarDef bossBar = session.bossBar;

        if (slot == ENABLED_SLOT) {
            replace(!bossBar.enabled(), bossBar.color(), bossBar.style(), bossBar.title());
        } else if (slot == COLOR_SLOT) {
            replace(bossBar.enabled(), nextEnum(BossBar.Color.values(), bossBar.color()), bossBar.style(),
                    bossBar.title());
        } else if (slot == STYLE_SLOT) {
            replace(bossBar.enabled(), bossBar.color(), nextEnum(BossBar.Overlay.values(), bossBar.style()),
                    bossBar.title());
        } else if (slot == TITLE_SLOT) {
            askOrClear(event, "gui.bossbar.prompt_title", ChatFormats.orNull(ChatFormats::text), title ->
                    replace(bossBar.enabled(), bossBar.color(), bossBar.style(), title));
        }
    }

    private void replace(boolean enabled, String color, String style, String title) {
        session.bossBar = new MobBossBarDef(enabled, color, style, title);
        build();
    }

    private <T extends Enum<T>> String nextEnum(T[] values, String currentName) {

        int currentIndex = -1;

        for (int i = 0; i < values.length; i++) {
            if (values[i].name().equalsIgnoreCase(currentName)) {
                currentIndex = i;
                break;
            }
        }

        return values[(currentIndex + 1) % values.length].name();
    }

}
