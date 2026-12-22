package com.sack.rpgroll.dungeons.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.access.EntryService;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Menú de entrada de un portal o un NPC: la mazmorra arriba y un botón por dificultad. */
public class DungeonEntryGUI extends InventoryGUI {

    static final String ID = "entry";
    static final int SIZE = 27;
    static final int INFO_SLOT = 4;
    static final int FIRST_DIFFICULTY_SLOT = 10;
    static final int MAX_DIFFICULTIES = 7;
    private static final Material[] TIERS = { Material.LIME_CONCRETE, Material.YELLOW_CONCRETE,
            Material.ORANGE_CONCRETE, Material.RED_CONCRETE, Material.PURPLE_CONCRETE, Material.BLACK_CONCRETE,
            Material.GRAY_CONCRETE };

    private final DungeonDefinition definition;
    private final EntryService entry;
    private final LangManager lang;
    private final List<DungeonDifficulty> difficulties;

    private DungeonEntryGUI(Player player, DungeonDefinition definition, EntryService entry, LangManager lang) {
        super(player, DungeonsMenus.title(ID, readable(ComponentUtils.parse(
                lang.raw("gui.entry.title", "name", definition.displayName())))), SIZE);
        this.definition = definition;
        this.entry = entry;
        this.lang = lang;
        this.difficulties = definition.difficulties().stream().limit(MAX_DIFFICULTIES).toList();
    }

    /** La placa dibujada del título es oscura y hay nombres en verde o morado oscuro: con fondo, va en dorado. */
    static Component readable(Component name) {
        return DungeonsMenus.drawn()
                ? Component.text(PlainTextComponentSerializer.plainText().serialize(name), NamedTextColor.GOLD) : name;
    }

    public static void open(Player player, DungeonDefinition definition, EntryService entry, LangManager lang) {
        new DungeonEntryGUI(player, definition, entry, lang).open();
    }

    @Override
    public void build() {

        clear();
        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, DungeonsMenus.filler());
        }
        setItem(INFO_SLOT, ItemBuilder.icon(definition.icon())
                .setName(ComponentUtils.parse(definition.displayName()).colorIfAbsent(NamedTextColor.WHITE))
                .setLore(ItemBuilder.toLoreLines(lang.raw("gui.entry.info", "min", definition.minPlayers(), "max",
                        definition.maxPlayers(), "minutes", definition.estimatedMinutes())))
                .build());
        for (int i = 0; i < difficulties.size(); i++) {
            DungeonDifficulty difficulty = difficulties.get(i);
            setItem(FIRST_DIFFICULTY_SLOT + i, new ItemBuilder(TIERS[i])
                    .setName(ComponentUtils.parse(difficulty.displayName()).colorIfAbsent(NamedTextColor.WHITE))
                    .setLore(ComponentUtils.parse(lang.raw("gui.entry.click")))
                    .build());
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int index = event.getSlot() - FIRST_DIFFICULTY_SLOT;
        if (index < 0 || index >= difficulties.size()) {
            return;
        }
        markSelectionMade();
        close();
        entry.enter(player, definition.id(), difficulties.get(index).id());
    }
}
