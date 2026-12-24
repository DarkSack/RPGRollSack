package com.sack.rpgroll.fx.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fx.core.EffectDefinition;
import com.sack.rpgroll.fx.core.EffectManager;
import com.sack.rpgroll.fx.engine.EffectContext;
import com.sack.rpgroll.fx.engine.EffectEngine;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class EffectBrowserGUI extends InventoryGUI {

    static final String ID = "effects";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int PREV_SLOT = 38;
    static final int NEW_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;
    private static final int DESCRIPTION_WIDTH = 38;

    private final EffectManager effectManager;
    private final EffectEngine engine;
    private final ChatPromptManager chatPromptManager;
    private final LangManager langManager;
    private final Pages<EffectDefinition> effects = new Pages<>(CONTENT_SLOTS);

    public EffectBrowserGUI(Player player, EffectManager effectManager, EffectEngine engine,
            ChatPromptManager chatPromptManager, LangManager langManager) {
        super(player, FxMenus.title(ID, langManager.component("browser.title")), SIZE);
        this.effectManager = effectManager;
        this.engine = engine;
        this.chatPromptManager = chatPromptManager;
        this.langManager = langManager;
    }

    @Override
    public void build() {

        // El menú se abre otra vez tras crear o editar algo: la lista se vuelve a leer.
        effects.show(List.copyOf(effectManager.getAll()));
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FxMenus.filler());
        }

        List<EffectDefinition> visible = effects.visible();

        for (int i = 0; i < visible.size(); i++) {

            EffectDefinition effect = visible.get(i);

            List<Component> lore = new ArrayList<>();

            for (String line : wrap(effect.description(), DESCRIPTION_WIDTH)) {
                lore.add(Component.text(line, NamedTextColor.GRAY));
            }

            if (!lore.isEmpty()) {
                lore.add(Component.empty());
            }

            lore.add(langManager.component("browser.item_lore_id", "id", effect.id()));
            lore.add(langManager.component("browser.item_lore_steps", "count", effect.steps().size()));
            lore.add(langManager.component("browser.item_lore_edit"));
            lore.add(langManager.component("browser.item_lore_test"));

            setItem(i, new ItemBuilder(iconOf(effect))
                    .setName(ComponentUtils.parse(effect.displayName()))
                    .setLore(lore)
                    .build());
        }

        if (effects.hasPrevious()) {
            setItem(PREV_SLOT, FxMenus.arrow(langManager, false));
        }

        if (effects.hasNext()) {
            setItem(NEXT_SLOT, FxMenus.arrow(langManager, true));
        }

        setItem(NEW_SLOT, FxMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(langManager.component("browser.new_effect_name"))
                .build()));

        setItem(BACK_SLOT, FxMenus.button(ItemBuilder.createCancelButton(langManager.raw("browser.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        List<EffectDefinition> visible = effects.visible();

        if (slot < visible.size()) {
            if (event.isRightClick()) {
                engine.play(visible.get(slot), EffectContext.of(player));
            } else {
                new EffectEditorGUI(player, visible.get(slot), effectManager, engine, chatPromptManager, langManager,
                        this::open).open();
            }
            return;
        }

        switch (slot) {
            case PREV_SLOT -> {
                effects.previous();
                build();
            }
            case NEXT_SLOT -> {
                effects.next();
                build();
            }
            case NEW_SLOT -> promptNew();
            case BACK_SLOT -> close();
            default -> {
            }
        }
    }

    private void promptNew() {
        chatPromptManager.prompt(player, langManager.raw("browser.new_effect_prompt"),
                value -> ChatFormats.read(player, langManager, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (effectManager.exists(id)) {
            langManager.send(player, "browser.id_exists");
            return;
        }

        effectManager.save(new EffectDefinition(id, id, "", List.of()));
    }

    /** El {@code icon} del YAML si es un material válido; si no, polvo de blaze. */
    private static Material iconOf(EffectDefinition effect) {

        Material material = effect.icon() == null ? null : Material.matchMaterial(effect.icon());
        return material != null && material.isItem() && !material.isAir() ? material : Material.BLAZE_POWDER;
    }

    /** Parte la descripción en líneas cortas para el lore (sin esto sale una sola línea kilométrica). */
    static List<String> wrap(String text, int width) {

        List<String> lines = new ArrayList<>();

        if (text == null || text.isBlank()) {
            return lines;
        }

        StringBuilder line = new StringBuilder();

        for (String word : text.trim().split("\\s+")) {

            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }

            if (line.length() > 0) {
                line.append(' ');
            }

            line.append(word);
        }

        if (line.length() > 0) {
            lines.add(line.toString());
        }

        return lines;
    }

}
