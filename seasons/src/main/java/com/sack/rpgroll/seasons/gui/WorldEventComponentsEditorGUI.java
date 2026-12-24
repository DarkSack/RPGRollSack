package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.WorldEvent;
import com.sack.rpgroll.seasons.core.WorldEventComponent;
import com.sack.rpgroll.seasons.core.WorldEventComponentType;
import com.sack.rpgroll.seasons.core.WorldEventManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class WorldEventComponentsEditorGUI extends InventoryGUI {

    static final String ID = "components";
    static final int SIZE = 54;
    static final int LIST_SLOTS = 45;
    static final int ADD_SLOT = 49;
    static final int BACK_SLOT = 53;

    private final WorldEventManager worldEventManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private WorldEvent current;

    public WorldEventComponentsEditorGUI(Player player, WorldEvent event, WorldEventManager worldEventManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.world_event_components_editor.title", "id", event.id())), SIZE);
        this.current = event;
        this.worldEventManager = worldEventManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(List<WorldEventComponent> components) {
        current = new WorldEvent(current.id(), current.displayName(), current.icon(), current.description(),
                current.durationTicks(), components);
        worldEventManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        List<WorldEventComponent> components = current.components();

        for (int i = 0; i < components.size() && i < LIST_SLOTS; i++) {
            setItem(i, componentItem(components.get(i), i));
        }

        setItem(ADD_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.world_event_components_editor.add"))
                .setLore(lang.component("gui.world_event_components_editor.add_lore_1"),
                        lang.component("gui.world_event_components_editor.add_lore_2"),
                        lang.component("gui.world_event_components_editor.add_lore_3"),
                        lang.component("gui.world_event_components_editor.add_lore_4"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    private org.bukkit.inventory.ItemStack componentItem(WorldEventComponent component, int index) {

        List<Component> lore = new ArrayList<>();

        for (var entry : component.params().entrySet()) {
            lore.add(Component.text(entry.getKey() + "=" + entry.getValue(), NamedTextColor.DARK_GRAY));
        }

        lore.add(chatPromptManager.lang().component("gui.common.shift_remove"));

        return new ItemBuilder(iconFor(component.type()))
                .setName(Component.text("#" + (index + 1) + " " + component.type(), NamedTextColor.AQUA))
                .setLore(lore)
                .build();
    }

    private Material iconFor(WorldEventComponentType type) {
        return switch (type) {
            case PARTICLE -> Material.BLAZE_POWDER;
            case SOUND -> Material.NOTE_BLOCK;
            case VISUAL -> Material.NETHER_STAR;
            case APPLY_EFFECT -> Material.POTION;
            case SPAWN_MOB -> Material.ZOMBIE_HEAD;
            case MESSAGE -> Material.PAPER;
            case COMMAND -> Material.COMMAND_BLOCK;
            case SET_WEATHER -> Material.WATER_BUCKET;
        };
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < current.components().size() && slot < LIST_SLOTS) {
            if (event.isShiftClick()) {
                List<WorldEventComponent> components = new ArrayList<>(current.components());
                components.remove(slot);
                replace(components);
            }
            return;
        }

        if (slot == ADD_SLOT) {
            promptAddComponent();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAddComponent() {

        LangManager lang = chatPromptManager.lang();
        chatPromptManager.prompt(player, lang.raw("gui.world_event_components_editor.prompt_add"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::component, added -> {
                    List<WorldEventComponent> components = new ArrayList<>(current.components());
                    components.add(added);
                    replace(components);
                }));
    }
}
