package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.gui.ChatFormats;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * Editor de stats del mob (health, damage, defense, speed, armor, crítico,
 * esquive, precisión...). Click izquierdo +1, shift+izquierdo +10, click
 * derecho -1, shift+derecho -10.
 */
public class MobStatsEditorGUI extends ListMenu {

    static final String BACKGROUND = "estadisticas";

    private final MobEditorSession session;

    public MobStatsEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.stats.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.stats.add_custom",
                "gui.stats.add_custom_hint");
        this.session = session;
        // Las propias de esta criatura que nadie registró: sin esto no se veían ni se podían quitar.
        session.stats.keySet().forEach(session.statRegistry::register);
    }

    private List<String> statIds() {
        return session.statRegistry.all().stream().sorted().toList();
    }

    @Override
    int count() {
        return statIds().size();
    }

    @Override
    ItemStack icon(int index) {
        String statId = statIds().get(index);
        double value = session.stats.getOrDefault(statId, 0.0);
        return item(value > 0 ? Material.REDSTONE : Material.GUNPOWDER,
                Component.text(formatName(statId) + ": " + number(value), NamedTextColor.RED),
                lang.component("gui.common.click_plus1_10"), lang.component("gui.common.click_minus1_10"));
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

    @Override
    void clickEntry(InventoryClickEvent event, int index) {

        String statId = statIds().get(index);
        double updated = ChatFormats.step(session.stats.getOrDefault(statId, 0.0), delta(event.getClick(), 1, 10));

        if (updated == 0) {
            session.stats.remove(statId);
        } else {
            session.stats.put(statId, updated);
        }

        build();
    }

    @Override
    void add() {
        ask("gui.stats.prompt_custom", ChatFormats::amount, stat -> {
            session.stats.put(stat.getKey(), stat.getValue());
            session.statRegistry.register(stat.getKey());
        });
    }

}
