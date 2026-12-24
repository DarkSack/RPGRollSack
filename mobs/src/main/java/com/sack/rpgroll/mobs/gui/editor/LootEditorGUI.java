package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.LootType;
import com.sack.rpgroll.mobs.core.MobLootEntry;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.integration.ItemsIntegration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Editor de la tabla de loot. Alta/edición por línea de chat:
 * {@code TIPO referencia cantidadMin cantidadMax probabilidad nivelMinimo scope}
 * (ej. {@code ITEM iron_sword 1 1 25 0 SHARED}).
 */
public class LootEditorGUI extends ListMenu {

    static final String BACKGROUND = "botin";

    private final MobEditorSession session;

    public LootEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.loot.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.loot.add", "gui.loot.format_hint1");
        this.session = session;
    }

    @Override
    int count() {
        return session.loot.size();
    }

    @Override
    ItemStack icon(int index) {
        MobLootEntry entry = session.loot.get(index);
        return item(iconFor(entry.type()), lang.component("gui.loot.entry_label", "type", entry.type(), "reference",
                entry.reference() != null ? entry.reference() : "-"),
                lang.component("gui.loot.entry_amount", "min", entry.amountMin(), "max", entry.amountMax()),
                lang.component("gui.loot.entry_chance", "chance", number(entry.chance()), "level",
                        entry.requiredLevel(), "scope", entry.scope()),
                lang.component("gui.loot.entry_hint"));
    }

    private Material iconFor(LootType type) {
        return switch (type) {
            case ITEM -> Material.CHEST;
            case MONEY -> Material.GOLD_INGOT;
            case EXPERIENCE -> Material.EXPERIENCE_BOTTLE;
            case COMMAND -> Material.COMMAND_BLOCK;
            case QUEST -> Material.WRITTEN_BOOK;
        };
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {
        if (event.isShiftClick()) {
            change(loot -> loot.remove(index));
            build();
        } else {
            askEntry("gui.loot.prompt_replace", entry -> change(loot -> loot.set(index, entry)));
        }
    }

    @Override
    void add() {
        askEntry("gui.loot.prompt_add", entry -> change(loot -> loot.add(entry)));
    }

    private void askEntry(String key, Consumer<MobLootEntry> action) {
        ask(key, line -> ChatFormats.loot(line, id -> ItemsIntegration.resolveItemStack(id) != null), action);
    }

    private void change(Consumer<List<MobLootEntry>> change) {
        List<MobLootEntry> updated = new ArrayList<>(session.loot);
        change.accept(updated);
        session.loot = updated;
    }

}
