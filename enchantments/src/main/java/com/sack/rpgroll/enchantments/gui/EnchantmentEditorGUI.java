package com.sack.rpgroll.enchantments.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.enchantments.core.CustomEnchantment;
import com.sack.rpgroll.enchantments.core.EnchantCategory;
import com.sack.rpgroll.enchantments.core.EnchantEffect;
import com.sack.rpgroll.enchantments.core.EnchantEffectType;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.core.Rarity;
import com.sack.rpgroll.enchantments.core.Trigger;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Editor de un encantamiento — identidad, rareza/nivel/probabilidad,
 * categorías y triggers (grillas clickeables) y su lista de efectos
 * (agregados vía sintaxis de una línea). "levels" (datos numéricos por
 * nivel), la descripción, la recarga y las habilidades extra se conservan al
 * guardar pero se editan en el archivo.
 */
public class EnchantmentEditorGUI extends InventoryGUI {

    static final String ID = "enchantment";
    static final int SIZE = 54;

    static final int NAME_SLOT = 0;
    static final int RARITY_SLOT = 1;
    static final int MAX_LEVEL_SLOT = 2;
    static final int CHANCE_SLOT = 3;
    static final int CONFLICTS_SLOT = 4;
    static final int CONDITIONS_SLOT = 5;

    static final int CATEGORY_ROW = 9;
    static final int TRIGGER_ROW = 18;

    static final int EFFECTS_ROW = 27;
    static final int ADD_EFFECT_SLOT = 44;
    static final int BACK_SLOT = 53;

    /** Cada fila enseña ocho y la novena casilla pasa página. */
    static final int ROW = 8;

    private int categoryPage;
    private int triggerPage;
    private int effectPage;

    private final EnchantmentManager enchantmentManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private CustomEnchantment current;

    public EnchantmentEditorGUI(Player player, CustomEnchantment enchantment, EnchantmentManager enchantmentManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, EnchantMenus.title(ID, chatPromptManager.lang().component("enchantment_editor_gui.title",
                "id", enchantment.id())), SIZE);
        this.current = enchantment;
        this.enchantmentManager = enchantmentManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = chatPromptManager.lang();
        this.onBack = onBack;
    }

    private void replace(CustomEnchantment updated) {
        // Los cambios de aquí no tocan lo que solo está en el archivo; al poner otra probabilidad, su fórmula sobra.
        CustomEnchantment.Extras extras = current.extras();
        current = updated.withExtras(updated.chance() == current.chance() ? extras
                : new CustomEnchantment.Extras(extras.description(), "", extras.cooldown(), extras.slots(),
                        extras.abilities()));
        enchantmentManager.save(current);
        build();
    }

    private static int pages(int size) {
        return Math.max(1, (size + ROW - 1) / ROW);
    }

    private void pageButton(int slot, int page, int size) {
        if (pages(size) > 1) {
            setItem(slot, EnchantMenus.arrow(
                    lang.component("station.super.page", "page", page + 1, "pages", pages(size))));
        }
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, EnchantMenus.filler());
        }

        setItem(NAME_SLOT, EnchantMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(ComponentUtils
                        .parse(lang.raw("enchantment_editor_gui.name_slot_name", "name", current.displayName()))
                        .colorIfAbsent(NamedTextColor.YELLOW))
                .setLore(lang.component("enchantment_editor_gui.click_new_value"))
                .build()));

        setItem(RARITY_SLOT, EnchantMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(ComponentUtils.parseWithDefault(lang.raw("enchantment_editor_gui.rarity_slot_name", "rarity",
                        current.rarity()), current.rarity().color()))
                .setLore(lang.component("enchantment_editor_gui.rarity_slot_lore"))
                .build()));

        setItem(MAX_LEVEL_SLOT, EnchantMenus.button(new ItemBuilder(Material.ANVIL)
                .setName(lang.component("enchantment_editor_gui.max_level_slot_name", "max_level",
                        current.maxLevel()))
                .setLore(lang.component("enchantment_editor_gui.max_level_slot_lore"))
                .build()));

        setItem(CHANCE_SLOT, EnchantMenus.button(new ItemBuilder(Material.GOLD_NUGGET)
                .setName(lang.component("enchantment_editor_gui.chance_slot_name", "chance", current.chance()))
                .setLore(lang.component("enchantment_editor_gui.chance_slot_lore"))
                .build()));

        setItem(CONFLICTS_SLOT, EnchantMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(lang.component("enchantment_editor_gui.conflicts_slot_name", "conflicts",
                        String.join(", ", current.conflicts())))
                .setLore(lang.component("enchantment_editor_gui.conflicts_slot_lore"))
                .build()));

        setItem(CONDITIONS_SLOT, EnchantMenus.button(new ItemBuilder(Material.BOOK)
                .setName(lang.component("enchantment_editor_gui.conditions_slot_name", "count",
                        current.conditions().size()))
                .setLore(lang.component("enchantment_editor_gui.conditions_slot_lore"))
                .build()));

        EnchantCategory[] categories = EnchantCategory.values();
        pageButton(CATEGORY_ROW + ROW, categoryPage, categories.length);
        for (int n = 0; n < ROW && categoryPage * ROW + n < categories.length; n++) {
            int i = categoryPage * ROW + n;
            boolean active = current.categories().contains(categories[i]);
            setItem(CATEGORY_ROW + n, new ItemBuilder(active ? Material.LIME_DYE : Material.GRAY_DYE)
                    .setName(Component.text(categories[i].name(), active ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                    .setLore(lang.component("enchantment_editor_gui.toggle_lore"))
                    .build());
        }

        Trigger[] triggers = Trigger.values();
        pageButton(TRIGGER_ROW + ROW, triggerPage, triggers.length);
        for (int n = 0; n < ROW && triggerPage * ROW + n < triggers.length; n++) {
            int i = triggerPage * ROW + n;
            boolean active = current.triggers().contains(triggers[i]);
            setItem(TRIGGER_ROW + n, new ItemBuilder(active ? Material.LIME_DYE : Material.GRAY_DYE)
                    .setName(Component.text(triggers[i].name(), active ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                    .setLore(lang.component("enchantment_editor_gui.toggle_lore"))
                    .build());
        }

        List<EnchantEffect> effects = current.effects();
        effectPage = Math.min(effectPage, pages(effects.size()) - 1);
        pageButton(EFFECTS_ROW + ROW, effectPage, effects.size());
        for (int n = 0; n < ROW && effectPage * ROW + n < effects.size(); n++) {
            EnchantEffect effect = effects.get(effectPage * ROW + n);
            setItem(EFFECTS_ROW + n, new ItemBuilder(Material.POTION)
                    .setName(Component.text(effect.type().name(), NamedTextColor.WHITE))
                    .setLore(Component.text(effect.params().toString(), NamedTextColor.GRAY),
                            lang.component("enchantment_editor_gui.effect_remove_hint"))
                    .build());
        }

        setItem(ADD_EFFECT_SLOT, EnchantMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("enchantment_editor_gui.add_effect_button"))
                .build()));

        setItem(BACK_SLOT, EnchantMenus.button(
                ItemBuilder.createCancelButton(lang.raw("enchantment_editor_gui.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        ClickType click = event.getClick();

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("enchantment_editor_gui.prompt_name"), value -> replace(new CustomEnchantment(
                    current.id(), value, current.rarity(), current.categories(), current.allowedItems(),
                    current.maxLevel(), current.levelData(), current.conflicts(), current.triggers(),
                    current.conditions(), current.chance(), current.effects())));
            return;
        }

        if (slot == RARITY_SLOT) {
            Rarity[] values = Rarity.values();
            Rarity next = values[(current.rarity().ordinal() + 1) % values.length];
            replace(new CustomEnchantment(current.id(), current.displayName(), next, current.categories(),
                    current.allowedItems(), current.maxLevel(), current.levelData(), current.conflicts(),
                    current.triggers(), current.conditions(), current.chance(), current.effects()));
            return;
        }

        if (slot == MAX_LEVEL_SLOT) {
            int delta = click == ClickType.RIGHT ? -1 : 1;
            replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                    current.categories(), current.allowedItems(), Math.max(1, current.maxLevel() + delta),
                    current.levelData(), current.conflicts(), current.triggers(), current.conditions(),
                    current.chance(), current.effects()));
            return;
        }

        if (slot == CHANCE_SLOT) {
            double delta = click == ClickType.RIGHT ? -5 : 5;
            replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                    current.categories(), current.allowedItems(), current.maxLevel(), current.levelData(),
                    current.conflicts(), current.triggers(), current.conditions(),
                    Math.max(1, Math.min(100, current.chance() + delta)), current.effects()));
            return;
        }

        if (slot == CONFLICTS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "enchantment_editor_gui.prompt_conflicts", value -> {
                List<String> conflicts = value.isBlank() ? List.of()
                        : List.of(value.toUpperCase(Locale.ROOT).split("\\s*,\\s*"));
                replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                        current.categories(), current.allowedItems(), current.maxLevel(), current.levelData(),
                        conflicts, current.triggers(), current.conditions(), current.chance(), current.effects()));
            });
            return;
        }

        if (slot == CONDITIONS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "enchantment_editor_gui.prompt_conditions", value -> {
                List<String> conditions = value.isBlank() ? List.of() : List.of(value.split("\\s*;\\s*"));
                replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                        current.categories(), current.allowedItems(), current.maxLevel(), current.levelData(),
                        current.conflicts(), current.triggers(), conditions, current.chance(), current.effects()));
            });
            return;
        }

        EnchantCategory[] categories = EnchantCategory.values();
        Trigger[] triggers = Trigger.values();

        if (slot == CATEGORY_ROW + ROW || slot == TRIGGER_ROW + ROW || slot == EFFECTS_ROW + ROW) {
            if (slot == CATEGORY_ROW + ROW) {
                categoryPage = (categoryPage + 1) % pages(categories.length);
            } else if (slot == TRIGGER_ROW + ROW) {
                triggerPage = (triggerPage + 1) % pages(triggers.length);
            } else {
                effectPage = (effectPage + 1) % pages(current.effects().size());
            }
            build();
            return;
        }

        int categoryIndex = categoryPage * ROW + slot - CATEGORY_ROW;
        if (slot >= CATEGORY_ROW && slot < CATEGORY_ROW + ROW && categoryIndex < categories.length) {
            EnchantCategory category = categories[categoryIndex];
            Set<EnchantCategory> updated = new LinkedHashSet<>(current.categories());
            if (!updated.remove(category)) {
                updated.add(category);
            }
            replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(), updated,
                    current.allowedItems(), current.maxLevel(), current.levelData(), current.conflicts(),
                    current.triggers(), current.conditions(), current.chance(), current.effects()));
            return;
        }

        int triggerIndex = triggerPage * ROW + slot - TRIGGER_ROW;
        if (slot >= TRIGGER_ROW && slot < TRIGGER_ROW + ROW && triggerIndex < triggers.length) {
            Trigger trigger = triggers[triggerIndex];
            Set<Trigger> updated = new LinkedHashSet<>(current.triggers());
            if (!updated.remove(trigger)) {
                updated.add(trigger);
            }
            replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(), current.categories(),
                    current.allowedItems(), current.maxLevel(), current.levelData(), current.conflicts(), updated,
                    current.conditions(), current.chance(), current.effects()));
            return;
        }

        int effectIndex = effectPage * ROW + slot - EFFECTS_ROW;
        if (slot >= EFFECTS_ROW && slot < EFFECTS_ROW + ROW && effectIndex < current.effects().size()) {

            if (event.isShiftClick()) {

                if (current.effects().size() <= 1 && current.extras().abilities().isEmpty()) {
                    lang.send(player, "enchantment_editor_gui.min_one_effect");
                    return;
                }

                List<EnchantEffect> updated = new ArrayList<>(current.effects());
                updated.remove(effectIndex);
                replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                        current.categories(), current.allowedItems(), current.maxLevel(), current.levelData(),
                        current.conflicts(), current.triggers(), current.conditions(), current.chance(), updated));
            }
            return;
        }

        if (slot == ADD_EFFECT_SLOT) {
            promptAddEffect();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptAddEffect() {
        String types = String.join(", ",
                java.util.Arrays.stream(EnchantEffectType.values()).map(Enum::name).toList());
        chatPromptManager.prompt(player,
                lang.raw("enchantment_editor_gui.prompt_add_effect", "types", types), value -> {

                    String[] parts = value.split(";");

                    EnchantEffectType type;
                    try {
                        type = EnchantEffectType.valueOf(parts[0].trim().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        lang.send(player, "enchantment_editor_gui.invalid_effect_type");
                        return;
                    }

                    java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
                    for (int i = 1; i < parts.length; i++) {
                        String[] kv = parts[i].split("=", 2);
                        if (kv.length == 2) {
                            params.put(kv[0].trim(), kv[1].trim());
                        }
                    }

                    List<EnchantEffect> updated = new ArrayList<>(current.effects());
                    updated.add(new EnchantEffect(type, params));

                    replace(new CustomEnchantment(current.id(), current.displayName(), current.rarity(),
                            current.categories(), current.allowedItems(), current.maxLevel(), current.levelData(),
                            current.conflicts(), current.triggers(), current.conditions(), current.chance(),
                            updated));
                });
    }

}
