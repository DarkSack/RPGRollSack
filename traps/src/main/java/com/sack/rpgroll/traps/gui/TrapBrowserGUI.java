package com.sack.rpgroll.traps.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapTrigger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class TrapBrowserGUI extends InventoryGUI {

    static final String BACKGROUND = "trampas";
    static final int SIZE = 45;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final TrapManager trapManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<TrapDefinition> traps = List.of();

    public TrapBrowserGUI(Player player, TrapManager trapManager, ChatPromptManager chatPromptManager) {
        super(player, TrapMenus.title(BACKGROUND, chatPromptManager.lang().component("gui.browser.title")), SIZE);
        this.trapManager = trapManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public void build() {
        traps = List.copyOf(trapManager.getAll()); // al volver del editor o de crear una, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, TrapMenus.filler());
        }

        for (int i = 0; i < traps.size() && i < 36; i++) {

            TrapDefinition trap = traps.get(i);

            setItem(i, com.sack.rpgroll.traps.item.ItemModels.apply(new ItemBuilder(trap.icon())
                    .setName(com.sack.rpgroll.util.ComponentUtils.parse(com.sack.rpgroll.traps.item.TrapTexts.name(lang, trap)).colorIfAbsent(NamedTextColor.YELLOW))
                    .setLore(Component.text(trap.id(), NamedTextColor.DARK_GRAY),
                            lang.component("gui.browser.trigger", "value", trap.trigger()),
                            lang.component("gui.browser.click_to_edit"))
                    .build(), "trap", trap.id()));
        }

        setItem(NEW_SLOT, TrapMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.browser.create_new"))
                .build()));

        setItem(BACK_SLOT, TrapMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.close"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < traps.size() && slot < 36) {
            new TrapEditorHubGUI(player, traps.get(slot), trapManager, chatPromptManager, this::open).open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            close();
        }
    }

    private void promptNew() {
        chatPromptManager.promptKey(player, "gui.browser.prompt_new_id", value ->
                ChatFormats.read(player, lang, value, ChatFormats::id, id -> {
                    if (trapManager.exists(id)) {
                        lang.send(player, "gui.browser.id_exists");
                        return;
                    }
                    trapManager.save(new TrapDefinition(id, id, "", Material.TRIPWIRE_HOOK, TrapTrigger.PRESSURE,
                            java.util.Map.of(), 1.5, List.of(), List.of(), 0, -1, List.of(), null, null));
                }));
    }

}
