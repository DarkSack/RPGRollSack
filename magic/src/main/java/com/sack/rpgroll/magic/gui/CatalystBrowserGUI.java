package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.core.CatalystManager;
import com.sack.rpgroll.magic.core.SpellCatalyst;
import com.sack.rpgroll.util.ComponentUtils;


import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class CatalystBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "catalizadores";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final CatalystManager catalystManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<SpellCatalyst> catalysts = List.of();

    public CatalystBrowserGUI(Player player, CatalystManager catalystManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, MagicMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.catalyst_browser.title")),
                SIZE);
        this.catalystManager = catalystManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        catalysts = List.copyOf(catalystManager.getAll()); // al volver del editor o de crear, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, MagicMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < catalysts.size() && i < 36; i++) {

            SpellCatalyst catalyst = catalysts.get(i);

            setItem(i, new ItemBuilder(SchoolBrowserGUI.parseMaterial(catalyst.material()))
                    .setName(ComponentUtils.parse(catalyst.displayName()))
                    .setLore(lang.component("gui.common.id_label", "id", catalyst.id()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, MagicMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.catalyst_browser.new"))
                .build()));

        setItem(BACK_SLOT, MagicMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < catalysts.size() && slot < 36) {
            new CatalystEditorGUI(player, catalysts.get(slot), catalystManager, chatPromptManager, this::open)
                    .open();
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
        chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.catalyst_browser.prompt_new_id"), value ->
                ChatFormats.read(player, chatPromptManager.lang(), value, ChatFormats::id, id -> {
                    if (catalystManager.exists(id)) {
                        chatPromptManager.lang().send(player, "gui.catalyst_browser.already_exists");
                        return;
                    }

                    SpellCatalyst catalyst = new SpellCatalyst(id, id, "BLAZE_ROD", "", 1.0, 1.0, 1.0);
                    catalystManager.save(catalyst);
                }));
    }

}
