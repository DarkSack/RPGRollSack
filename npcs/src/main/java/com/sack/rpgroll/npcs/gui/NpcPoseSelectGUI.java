package com.sack.rpgroll.npcs.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.npcs.core.NpcEditSession;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.HashMap;
import java.util.Map;

public class NpcPoseSelectGUI extends InventoryGUI {

    static final String ID = "poses";
    static final int SIZE = 27;
    static final int FIRST_SLOT = 10;
    static final int BACK_SLOT = 22;

    /** Las que admite el Mannequin; SITTING, por ejemplo, no existe para una entidad con forma de
     * jugador. El fondo dibuja una encima de cada casilla, en este orden. */
    static final String[] POSES = { "STANDING", "SNEAKING", "SWIMMING", "SLEEPING", "FALL_FLYING" };

    private final NpcEditSession session;
    private final NpcAdminGUI parent;
    private final LangManager langManager;
    private final Map<Integer, String> slotToPose = new HashMap<>();

    public NpcPoseSelectGUI(Player player, NpcEditSession session, NpcAdminGUI parent, LangManager langManager) {
        super(player, NpcsMenus.title(ID, langManager.component("pose.title")), SIZE);
        this.session = session;
        this.parent = parent;
        this.langManager = langManager;
    }

    @Override
    public void build() {

        clear();
        slotToPose.clear();

        for (int i = 0; i < 9; i++) {
            setItem(i, NpcsMenus.filler());
        }

        int slot = FIRST_SLOT;
        for (String pose : POSES) {

            boolean selected = pose.equals(session.getPose());

            setItem(slot, new ItemBuilder(selected ? Material.LIME_DYE : Material.GRAY_DYE)
                    .setName(Component.text(pose, selected ? NamedTextColor.GREEN : NamedTextColor.WHITE))
                    .build());

            slotToPose.put(slot, pose);
            slot++;
        }

        for (int i = 18; i < 27; i++) {
            setItem(i, NpcsMenus.filler());
        }

        setItem(BACK_SLOT, NpcsMenus.button(ItemBuilder.createCancelButton(langManager.raw("pose.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getRawSlot();

        if (slot == BACK_SLOT) {
            close();
            parent.reopen();
            return;
        }

        String pose = slotToPose.get(slot);
        if (pose != null) {
            session.setPose(pose);
            close();
            parent.reopen();
        }
    }

}