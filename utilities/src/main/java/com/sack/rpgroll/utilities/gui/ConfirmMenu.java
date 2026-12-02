package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Pregunta de sí o no: «sí» cierra y ejecuta {@code onYes}; «no» ejecuta {@code onNo} (volver al menú anterior). */
public final class ConfirmMenu extends InventoryGUI {
    public static final String ID = "confirm";
    private static final int YES = 11;
    private static final int QUESTION = 13;
    private static final int NO = 15;

    private final LangManager lang;
    private final Component question;
    private final Runnable onYes;
    private final Runnable onNo;

    public ConfirmMenu(Player player, LangManager lang, Component question, Runnable onYes, Runnable onNo) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.confirm.title")), 27);
        this.lang = lang;
        this.question = question;
        this.onYes = onYes;
        this.onNo = onNo;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        setItem(YES, skin.button(new ItemBuilder(Material.LIME_CONCRETE).setName(lang.component("menu.confirm.yes")).build()));
        setItem(QUESTION, new ItemBuilder(Material.PAPER).setName(question).build()); // la pregunta cambia: se ve
        setItem(NO, skin.button(new ItemBuilder(Material.RED_CONCRETE).setName(lang.component("menu.confirm.no")).build()));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        if (event.getRawSlot() == YES) {
            close();
            onYes.run();
        } else if (event.getRawSlot() == NO) {
            onNo.run();
        }
    }
}
