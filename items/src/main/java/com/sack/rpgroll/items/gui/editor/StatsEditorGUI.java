package com.sack.rpgroll.items.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.items.core.ItemFactory;
import com.sack.rpgroll.items.gui.ChatFormats;
import com.sack.rpgroll.items.gui.ItemMenus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.Map;
import java.util.Arrays;

/**
 * Editor de stats RPGRoll (virtuales, agregadas por el motor de stats) y
 * atributos vanilla reales (visibles en el tooltip nativo de Minecraft).
 * Click izquierdo +1, shift+izquierdo +10, click derecho -1, shift+derecho
 * -10 — sin necesidad de tipear números para los ajustes más comunes.
 */
public class StatsEditorGUI extends InventoryGUI {

    public static final String BACKGROUND = "estadisticas";
    public static final int SIZE = 54;

    private static final String[] VANILLA_ATTRIBUTES = {
            "MAX_HEALTH", "ATTACK_DAMAGE", "ATTACK_SPEED", "MOVEMENT_SPEED",
            "ARMOR", "ARMOR_TOUGHNESS", "KNOCKBACK_RESISTANCE", "LUCK"
    };

    public static final int ADD_CUSTOM_STAT_SLOT = 27;
    public static final int ATTRIBUTES_START_SLOT = 36;
    public static final int ADD_CUSTOM_ATTRIBUTE_SLOT = 44;
    /** Los stats que caben en una página. */
    public static final int PAGE = 27;
    public static final int PREV_SLOT = 45;
    public static final int NEXT_SLOT = 53;
    public static final int BACK_SLOT = 49;

    private final EditorSession session;
    private final LangManager lang;
    private final Runnable onBack;
    private List<String> statIds = List.of();
    private int page;

    public StatsEditorGUI(Player player, EditorSession session, Runnable onBack) {
        super(player, ItemMenus.title(BACKGROUND, session.chatPromptManager.lang().component("editor.stats.title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
        this.onBack = onBack;
    }

    @Override
    public void build() {

        // Los que registró alguien y los que tenga este ítem, que pueden ser de un módulo que ya no está.
        TreeSet<String> known = new TreeSet<>(session.statRegistry.all());
        known.addAll(session.stats.keySet());
        statIds = List.copyOf(known);
        page = Math.min(page, (statIds.size() - 1) / PAGE);

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.filler());
        }

        // Fila 27-35 separa "stats custom" de "atributos vanilla"; 45-53 es la
        // fila de control (solo Volver acá).
        for (int slot = 27; slot <= 35; slot++) {
            setItem(slot, ItemMenus.pane(Material.ORANGE_STAINED_GLASS_PANE,
                    lang.component("editor.stats.vanilla_attributes_label")));
        }
        for (int slot = 45; slot < SIZE; slot++) {
            setItem(slot, ItemMenus.control());
        }

        for (int i = 0; i < PAGE && page * PAGE + i < statIds.size(); i++) {
            String statId = statIds.get(page * PAGE + i);
            setItem(i, statItem(statId, session.stats.getOrDefault(statId, 0.0)));
        }
        if (page > 0) {
            setItem(PREV_SLOT, ItemMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.browser.prev")).build(), "previous"));
        }
        if ((page + 1) * PAGE < statIds.size()) {
            setItem(NEXT_SLOT, ItemMenus.drawn(new ItemBuilder(Material.ARROW)
                    .setName(lang.component("gui.browser.next")).build(), "next"));
        }

        setItem(ADD_CUSTOM_STAT_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.stats.add_custom_stat"))
                .setLore(lang.component("editor.stats.click_new_chat"))
                .build()));

        for (int i = 0; i < VANILLA_ATTRIBUTES.length; i++) {

            String attribute = VANILLA_ATTRIBUTES[i];
            setItem(ATTRIBUTES_START_SLOT + i,
                    attributeItem(attribute, session.attributeModifiers.getOrDefault(key(attribute), 0.0)));
        }

        setItem(ADD_CUSTOM_ATTRIBUTE_SLOT, ItemMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.stats.add_custom_attribute"))
                .setLore(otherAttributes())
                .build()));

        setItem(BACK_SLOT, ItemMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.common.back"))));
    }

    private org.bukkit.inventory.ItemStack statItem(String statId, double value) {
        return new ItemBuilder(value > 0 ? Material.REDSTONE : Material.GUNPOWDER)
                .setName(Component.text(formatName(statId) + ": " + formatNumber(value), NamedTextColor.RED))
                .setLore(lang.component("editor.stats.stat_hint1"), lang.component("editor.stats.stat_hint2"))
                .build();
    }

    private org.bukkit.inventory.ItemStack attributeItem(String attribute, double value) {
        return new ItemBuilder(value > 0 ? Material.DIAMOND : Material.FLINT)
                .setName(Component.text(formatName(attribute) + ": " + formatNumber(value), NamedTextColor.AQUA))
                .setLore(lang.component("editor.stats.attribute_hint1"), lang.component("editor.stats.attribute_hint2"))
                .build();
    }

    private String formatName(String key) {

        String[] parts = key.toLowerCase(Locale.ROOT).split("_");
        StringBuilder result = new StringBuilder();

        for (String part : parts) {
            if (!result.isEmpty()) {
                result.append(" ");
            }
            if (!part.isEmpty()) {
                result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }

        return result.toString();
    }

    private String formatNumber(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    private double delta(ClickType click) {
        return switch (click) {
            case LEFT -> 1;
            case SHIFT_LEFT -> 10;
            case RIGHT -> -1;
            case SHIFT_RIGHT -> -10;
            default -> 0;
        };
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < PAGE) {
            if (page * PAGE + slot < statIds.size()) {
                adjustStat(statIds.get(page * PAGE + slot), event.getClick());
            }
            return;
        }

        if (slot == ADD_CUSTOM_STAT_SLOT) {
            promptCustomStat();
            return;
        }

        if (slot >= ATTRIBUTES_START_SLOT && slot < ATTRIBUTES_START_SLOT + VANILLA_ATTRIBUTES.length) {
            adjustAttribute(VANILLA_ATTRIBUTES[slot - ATTRIBUTES_START_SLOT], event.getClick());
            return;
        }

        if (slot == ADD_CUSTOM_ATTRIBUTE_SLOT) {
            promptCustomAttribute();
            return;
        }

        if (slot == PREV_SLOT && page > 0) {
            page--;
            build();
            return;
        }
        if (slot == NEXT_SLOT && (page + 1) * PAGE < statIds.size()) {
            page++;
            build();
            return;
        }
        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void adjustStat(String statId, ClickType click) {

        double delta = delta(click);
        if (delta == 0) {
            return;
        }

        set(session.stats, statId, ChatFormats.step(session.stats.getOrDefault(statId, 0.0), delta));
        build();
    }

    private void adjustAttribute(String attribute, ClickType click) {

        double delta = delta(click);
        if (delta == 0) {
            return;
        }

        String key = key(attribute);
        set(session.attributeModifiers, key,
                ChatFormats.step(session.attributeModifiers.getOrDefault(key, 0.0), delta));
        build();
    }

    private void promptCustomStat() {
        session.chatPromptManager.prompt(player, lang.raw("editor.stats.prompt_custom_stat"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::stat, stat -> {
                    set(session.stats, stat.getKey(), stat.getValue());
                    session.statRegistry.register(stat.getKey());
                }));
    }

    private void promptCustomAttribute() {
        session.chatPromptManager.prompt(player, lang.raw("editor.stats.prompt_custom_attribute"),
                value -> ChatFormats.read(player, lang, value, line -> {
                    Map.Entry<String, Double> attribute = ChatFormats.stat(line);
                    if (!ItemFactory.isAttribute(attribute.getKey())) {
                        throw new IllegalArgumentException(line);
                    }
                    return attribute;
                }, attribute -> set(session.attributeModifiers, attribute.getKey(), attribute.getValue())));
    }

    /** Un 0 lo quita. */
    private static void set(Map<String, Double> values, String key, double value) {
        if (value == 0) {
            values.remove(key);
        } else {
            values.put(key, value);
        }
    }

    /** Como los lee el parser: en mayúsculas no encontraba los del archivo y los guardaba dos veces. */
    private static String key(String attribute) {
        return attribute.toLowerCase(Locale.ROOT);
    }

    /** Los atributos del ítem que no tienen casilla propia. */
    private List<Component> otherAttributes() {
        List<Component> lore = new ArrayList<>();
        lore.add(lang.component("editor.stats.click_new_chat"));
        List<String> shown = Arrays.stream(VANILLA_ATTRIBUTES).map(StatsEditorGUI::key).toList();
        session.attributeModifiers.forEach((key, value) -> {
            if (!shown.contains(key)) {
                lore.add(Component.text(formatName(key) + ": " + formatNumber(value), NamedTextColor.AQUA));
            }
        });
        return lore;
    }
}
