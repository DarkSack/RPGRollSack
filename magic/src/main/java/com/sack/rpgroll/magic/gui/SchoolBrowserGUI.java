package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.core.MagicSchool;
import com.sack.rpgroll.magic.core.SchoolManager;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SchoolBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "escuelas";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final SchoolManager schoolManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<MagicSchool> schools = List.of();

    public SchoolBrowserGUI(Player player, SchoolManager schoolManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, MagicMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.school_browser.title")),
                SIZE);
        this.schoolManager = schoolManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        schools = List.copyOf(schoolManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, MagicMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < schools.size() && i < 36; i++) {

            MagicSchool school = schools.get(i);
            NamedTextColor color = parseColor(school.color());

            setItem(i, new ItemBuilder(parseMaterial(school.icon()))
                    .setName(ComponentUtils.parseWithDefault(school.displayName(), color))
                    .setLore(lang.component("gui.common.id_label", "id", school.id()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, MagicMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.school_browser.new"))
                .build()));

        setItem(BACK_SLOT, MagicMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < schools.size() && slot < 36) {
            new SchoolEditorGUI(player, schools.get(slot), schoolManager, chatPromptManager, this::open).open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.school_browser.prompt_new_id"), value ->
                ChatFormats.read(player, chatPromptManager.lang(), value, ChatFormats::id, id -> {
                    if (schoolManager.exists(id)) {
                        chatPromptManager.lang().send(player, "gui.school_browser.already_exists");
                        return;
                    }

                    MagicSchool school = new MagicSchool(id, id, "WHITE", "BOOK", "", null, null, Map.of(), Map.of());
                    schoolManager.save(school);
                }));
    }

    static Material parseMaterial(String raw) {
        try {
            return Material.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Material.BOOK;
        }
    }

    static NamedTextColor parseColor(String raw) {
        NamedTextColor color = NamedTextColor.NAMES.value(raw.trim().toLowerCase(Locale.ROOT));
        return color != null ? color : NamedTextColor.WHITE;
    }

}
