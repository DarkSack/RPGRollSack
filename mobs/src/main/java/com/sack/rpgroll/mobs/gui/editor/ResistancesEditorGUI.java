package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobWeakness;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.Strip;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** Editor de resistencias (% de reducción por elemento) y debilidades (% de daño extra). */
public class ResistancesEditorGUI extends EditorMenu {

    static final String BACKGROUND = "resistencias";
    static final int SIZE = 45;

    private static final List<String> ELEMENTS = List.of("fire", "water", "ice", "electric", "poison", "dark", "magic",
            "explosion", "arrow");
    private static final List<Material> ICONS = List.of(Material.BLAZE_POWDER, Material.WATER_BUCKET, Material.ICE,
            Material.LIGHTNING_ROD, Material.SPIDER_EYE, Material.ECHO_SHARD, Material.ENCHANTED_BOOK, Material.TNT,
            Material.ARROW);

    static final int ADD_CUSTOM_RESISTANCE_SLOT = 17;
    static final int ADD_WEAKNESS_SLOT = 35;
    static final int BACK_SLOT = 44;

    private final MobEditorSession session;
    private final Strip custom = new Strip(9, 8);
    private final Strip weaknesses = new Strip(18, 17);

    public ResistancesEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.resistances.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    /** Las que no son de un elemento de los nueve: se guardaban, pero no se veían ni se podían quitar. */
    private List<String> customIds() {
        return session.resistances.keySet().stream().filter(id -> !ELEMENTS.contains(id)).sorted().toList();
    }

    @Override
    void draw() {

        for (int i = 0; i < ELEMENTS.size(); i++) {
            setItem(i, item(ICONS.get(i), label(ELEMENTS.get(i)), lang.component("gui.common.click_plus5_25"),
                    lang.component("gui.common.click_minus5_25")));
        }

        List<String> ids = customIds();
        drawStrip(custom, ids.size(), i -> item(Material.IRON_INGOT, label(ids.get(i)),
                lang.component("gui.common.shift_remove_dark")));

        button(ADD_CUSTOM_RESISTANCE_SLOT, Material.EMERALD, lang.component("gui.resistances.custom"),
                lang.component("gui.resistances.custom_hint"));

        drawStrip(weaknesses, session.weaknesses.size(), i -> {
            MobWeakness weakness = session.weaknesses.get(i);
            return item(Material.TNT, lang.component("gui.resistances.weakness_label", "type", weakness.type(), "key",
                    weakness.key(), "value", number(weakness.extraDamagePercent())),
                    lang.component("gui.common.shift_remove_dark"));
        });

        button(ADD_WEAKNESS_SLOT, Material.EMERALD, lang.component("gui.resistances.add_weakness"),
                lang.component("gui.resistances.add_weakness_hint1"),
                lang.component("gui.resistances.add_weakness_hint2"));
    }

    private net.kyori.adventure.text.Component label(String element) {
        return lang.component("gui.resistances.entry_label", "element",
                Character.toUpperCase(element.charAt(0)) + element.substring(1), "value",
                number(session.resistances.getOrDefault(element, 0.0)));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        if (slot < ELEMENTS.size()) {
            adjust(ELEMENTS.get(slot), delta(event.getClick(), 5, 25));
        } else if (slot == ADD_CUSTOM_RESISTANCE_SLOT) {
            ask("gui.resistances.prompt_custom", ChatFormats::amount, resistance ->
                    session.resistances.put(resistance.getKey(), resistance.getValue()));
        } else if (slot == ADD_WEAKNESS_SLOT) {
            ask("gui.resistances.prompt_weakness", ChatFormats::weakness, weakness -> {
                List<MobWeakness> updated = new ArrayList<>(session.weaknesses);
                updated.add(weakness);
                session.weaknesses = updated;
            });
        } else {
            List<String> ids = customIds();
            if (!clickStrip(event, custom, ids.size(), index -> session.resistances.remove(ids.get(index)))) {
                clickStrip(event, weaknesses, session.weaknesses.size(), index -> session.weaknesses.remove(index));
            }
        }
    }

    private void adjust(String element, double delta) {

        double updated = Math.max(0, ChatFormats.step(session.resistances.getOrDefault(element, 0.0), delta));

        if (updated == 0) {
            session.resistances.remove(element);
        } else {
            session.resistances.put(element, updated);
        }

        build();
    }

}
