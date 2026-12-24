package com.sack.rpgroll.traps.gui.turret;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.traps.gui.ChatFormats;
import com.sack.rpgroll.traps.gui.TrapMenus;
import com.sack.rpgroll.traps.item.ItemModels;
import com.sack.rpgroll.traps.turret.TurretDefinition;
import com.sack.rpgroll.traps.turret.TurretManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class TurretBrowserGUI extends InventoryGUI {

    public static final String BACKGROUND = "torretas";
    public static final int SIZE = 45;
    public static final int NEW_SLOT = 40;
    public static final int BACK_SLOT = 44;

    private final TurretManager turretManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<TurretDefinition> turrets = List.of();

    public TurretBrowserGUI(Player player, TurretManager turretManager, ChatPromptManager chatPromptManager) {
        super(player, TrapMenus.title(BACKGROUND, chatPromptManager.lang()
                .component("gui.turret.browser.title")), SIZE);
        this.turretManager = turretManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public void build() {
        turrets = List.copyOf(turretManager.getAll()); // al volver del editor o de crear una, ya cambió

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, TrapMenus.filler());
        }

        for (int i = 0; i < turrets.size() && i < 36; i++) {

            TurretDefinition turret = turrets.get(i);

            setItem(i, ItemModels.apply(new ItemBuilder(turret.model())
                    .setName(com.sack.rpgroll.util.ComponentUtils.parse(turret.displayName()).colorIfAbsent(NamedTextColor.YELLOW))
                    .setLore(Component.text(turret.id(), NamedTextColor.DARK_GRAY),
                            lang.component("gui.turret.browser.radius", "value", turret.radius()),
                            lang.component("gui.browser.click_to_edit"))
                    .build(), "turret", turret.id()));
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

        if (slot < turrets.size() && slot < 36) {
            new TurretEditorGUI(player, turrets.get(slot), turretManager, chatPromptManager, this::open).open();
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
                    if (turretManager.exists(id)) {
                        lang.send(player, "gui.browser.id_exists");
                        return;
                    }
                    turretManager.save(new TurretDefinition(id, id, "", 12.0, true, true, 20, List.of(), null, null,
                            null, null, 0, -1));
                }));
    }

}
