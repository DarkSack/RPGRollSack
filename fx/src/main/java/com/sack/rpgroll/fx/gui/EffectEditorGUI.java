package com.sack.rpgroll.fx.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fx.core.EffectDefinition;
import com.sack.rpgroll.fx.core.EffectManager;
import com.sack.rpgroll.fx.core.EffectStep;
import com.sack.rpgroll.fx.core.EffectStepType;
import com.sack.rpgroll.fx.engine.EffectContext;
import com.sack.rpgroll.fx.engine.EffectEngine;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor de un {@link EffectDefinition}: nombre, descripción, y su lista de
 * steps (agregar/quitar por chat con la misma sintaxis compacta que el
 * resto del proyecto: {@code TIPO delay clave=valor,clave2=valor2}). El
 * botón "Probar" dispara el efecto completo sobre vos mismo ahí mismo, sin
 * salir de la GUI — al ser algo visual/sonoro, probarlo en el momento vale
 * mucho más que leer los parámetros.
 */
public class EffectEditorGUI extends InventoryGUI {

    static final String ID = "effect";
    static final int SIZE = 54;

    static final int DISPLAY_NAME_SLOT = 10;
    static final int DESCRIPTION_SLOT = 11;
    static final int TEST_SLOT = 13;

    static final int STEPS_START_SLOT = 18;
    static final int STEPS_PER_PAGE = 18;
    static final int PREV_SLOT = 38;
    static final int ADD_STEP_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 49;

    private final EffectManager manager;
    private final EffectEngine engine;
    private final ChatPromptManager chatPromptManager;
    private final LangManager langManager;
    private final Runnable onBack;
    private final Pages<EffectStep> steps = new Pages<>(STEPS_PER_PAGE);
    private EffectDefinition current;

    public EffectEditorGUI(Player player, EffectDefinition effect, EffectManager manager, EffectEngine engine,
            ChatPromptManager chatPromptManager, LangManager langManager, Runnable onBack) {
        super(player, FxMenus.title(ID, langManager.component("editor.title", "id", effect.id(),
                "name", ChatFormats.plain(effect.displayName()))), SIZE);
        this.current = effect;
        this.manager = manager;
        this.engine = engine;
        this.chatPromptManager = chatPromptManager;
        this.langManager = langManager;
        this.onBack = onBack;
    }

    private void replace(EffectDefinition updated) {
        current = updated;
        manager.save(current);
        build();
    }

    @Override
    public void build() {

        steps.show(current.steps());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, FxMenus.filler());
        }

        setItem(DISPLAY_NAME_SLOT, FxMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(langManager.component("editor.name_item", "name", current.displayName()))
                .setLore(langManager.component("editor.name_lore_hint"))
                .build()));

        // BOOK y no WRITTEN_BOOK: el libro escrito añade su propio «Original» al tooltip.
        setItem(DESCRIPTION_SLOT, FxMenus.button(new ItemBuilder(Material.BOOK)
                .setName(langManager.component("editor.description_item"))
                .setLore(ItemBuilder.toLoreLines((current.description().isBlank()
                        ? langManager.raw("editor.description_empty")
                        : "&7" + String.join("\n&7", EffectBrowserGUI.wrap(current.description(), 38)))
                        + "\n" + langManager.raw("editor.clear_hint")))
                .build()));

        setItem(TEST_SLOT, FxMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(langManager.component("editor.test_item"))
                .setLore(langManager.component("editor.item_lore_steps", "count", current.steps().size()))
                .build()));

        List<EffectStep> visible = steps.visible();

        for (int i = 0; i < visible.size(); i++) {
            setItem(STEPS_START_SLOT + i, stepItem(visible.get(i), steps.first() + i));
        }

        if (steps.hasPrevious()) {
            setItem(PREV_SLOT, FxMenus.arrow(langManager, false));
        }

        if (steps.hasNext()) {
            setItem(NEXT_SLOT, FxMenus.arrow(langManager, true));
        }

        setItem(ADD_STEP_SLOT, FxMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(langManager.component("editor.add_step_item"))
                .setLore(langManager.component("editor.add_step_lore_syntax"),
                        langManager.component("editor.add_step_lore_example_particle"),
                        langManager.component("editor.add_step_lore_example_sound"))
                .build()));

        setItem(BACK_SLOT, FxMenus.button(ItemBuilder.createCancelButton(langManager.raw("editor.back_button"))));
    }

    private org.bukkit.inventory.ItemStack stepItem(EffectStep step, int index) {

        List<Component> lore = new ArrayList<>();
        lore.add(langManager.component("editor.step_delay_lore", "ticks", step.delayTicks()));

        for (var entry : step.params().entrySet()) {
            lore.add(Component.text(entry.getKey() + "=" + entry.getValue(), NamedTextColor.DARK_GRAY));
        }

        lore.add(langManager.component("editor.step_remove_hint"));

        return new ItemBuilder(iconFor(step.type()))
                .setName(Component.text("#" + (index + 1) + " " + step.type(), NamedTextColor.AQUA))
                .setLore(lore)
                .build();
    }

    private Material iconFor(EffectStepType type) {
        return switch (type) {
            case PARTICLE -> Material.BLAZE_POWDER;
            case SOUND -> Material.NOTE_BLOCK;
            case TITLE -> Material.OAK_SIGN;
            case ACTIONBAR -> Material.PAPER;
            case BOSSBAR -> Material.DRAGON_HEAD;
            case POTION -> Material.POTION;
            // El cohete añade su «Duración del vuelo» al tooltip; la carga ígnea no.
            case FIREWORK -> Material.FIRE_CHARGE;
            case LIGHTNING -> Material.LIGHTNING_ROD;
        };
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == DISPLAY_NAME_SLOT) {
            promptRename();
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "editor.description_prompt",
                    value -> replace(new EffectDefinition(current.id(), current.displayName(), value, current.steps(),
                            current.icon())));
            return;
        }

        if (slot == TEST_SLOT) {
            engine.play(current, EffectContext.of(player));
            langManager.send(player, "editor.test_playing", "id", current.id());
            return;
        }

        int stepIndex = slot - STEPS_START_SLOT;
        if (stepIndex >= 0 && stepIndex < steps.visible().size()) {
            if (event.isShiftClick()) {
                removeStep(steps.first() + stepIndex);
            }
            return;
        }

        if (slot == PREV_SLOT) {
            steps.previous();
            build();
            return;
        }

        if (slot == NEXT_SLOT) {
            steps.next();
            build();
            return;
        }

        if (slot == ADD_STEP_SLOT) {
            promptAddStep();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptRename() {
        chatPromptManager.prompt(player, langManager.raw("editor.rename_prompt"),
                value -> replace(new EffectDefinition(current.id(), value, current.description(), current.steps(),
                        current.icon())));
    }

    private void removeStep(int index) {
        List<EffectStep> left = new ArrayList<>(current.steps());
        left.remove(index);
        replace(new EffectDefinition(current.id(), current.displayName(), current.description(), left,
                current.icon()));
    }

    private void promptAddStep() {
        chatPromptManager.prompt(player, langManager.raw("editor.add_step_prompt"),
                value -> ChatFormats.read(player, langManager, value, ChatFormats::step, this::addStep));
    }

    private void addStep(EffectStep step) {
        List<EffectStep> more = new ArrayList<>(current.steps());
        more.add(step);
        replace(new EffectDefinition(current.id(), current.displayName(), current.description(), more,
                current.icon()));
    }

}
