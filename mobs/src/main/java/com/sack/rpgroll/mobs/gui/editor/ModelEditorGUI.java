package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.MobMenus;
import com.sack.rpgroll.mobs.integration.ItemsIntegration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Editor de apariencia: tipo base, escala, brillo, invisibilidad, ModelEngine id, equipo visible y skins. */
public class ModelEditorGUI extends EditorMenu {

    static final String BACKGROUND = "modelo";
    static final int SIZE = 36;

    static final int BASE_TYPE_SLOT = 10;
    static final int SCALE_SLOT = 11;
    static final int GLOW_SLOT = 12;
    static final int INVISIBLE_SLOT = 13;
    static final int MODEL_ENGINE_SLOT = 14;
    static final int SKINS_SLOT = 15;

    static final int EQUIPMENT_START_SLOT = 18;
    static final String[] EQUIPMENT_SLOTS = {"HAND", "OFFHAND", "HEAD", "CHEST", "LEGS", "FEET"};

    static final int BACK_SLOT = 31;

    private final MobEditorSession session;

    public ModelEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.model.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {

        MobModel model = session.model;

        button(BASE_TYPE_SLOT, Material.SPAWNER, lang.component("gui.model.base_type_label", "value",
                model.baseEntityType()), lang.component("gui.model.base_type_hint"));

        button(SCALE_SLOT, Material.SLIME_BALL, lang.component("gui.model.scale_label", "value",
                number(model.scale())), lang.component("gui.model.scale_hint1"),
                lang.component("gui.model.scale_hint2"));

        setItem(GLOW_SLOT, MobMenus.lamp(item(model.glow() ? Material.GLOWSTONE_DUST : Material.GUNPOWDER,
                lang.component("gui.model.glow_label", "value", model.glow()),
                lang.component("gui.common.click_toggle")), "brillo", model.glow()));

        setItem(INVISIBLE_SLOT, MobMenus.lamp(item(model.invisible() ? Material.GLASS : Material.STONE,
                lang.component("gui.model.invisible_label", "value", model.invisible()),
                lang.component("gui.common.click_toggle")), "invisible", model.invisible()));

        button(MODEL_ENGINE_SLOT, Material.ARMOR_STAND, lang.component("gui.model.modelengine_label", "value",
                model.modelEngineId() != null ? model.modelEngineId() : lang.raw("gui.common.none_label")),
                lang.component("gui.model.modelengine_note"),
                lang.component("gui.common.click_write_shift_remove"));

        button(SKINS_SLOT, Material.ARMOR_STAND, lang.component("gui.model.skins_label", "count",
                model.skins().size()), lang.component("gui.model.skins_hint"));

        for (int i = 0; i < EQUIPMENT_SLOTS.length; i++) {
            String key = EQUIPMENT_SLOTS[i];
            String reference = model.equipment().get(key);
            setItem(EQUIPMENT_START_SLOT + i, item(equipmentIcon(reference),
                    lang.component("gui.model.equipment_label", "slot", key, "value",
                            reference != null ? reference : lang.raw("gui.model.empty_label")),
                    lang.component("gui.model.equipment_hint"), lang.component("gui.common.shift_remove_hint")));
        }
    }

    private static Material equipmentIcon(String reference) {
        if (reference == null) {
            return Material.BARRIER;
        }
        Material material = Material.getMaterial(reference.toUpperCase(Locale.ROOT));
        return material == null || !material.isItem() ? Material.IRON_CHESTPLATE : material;
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        MobModel model = session.model;

        if (slot == BASE_TYPE_SLOT) {
            ask("gui.model.prompt_base_type", ChatFormats::entity, type -> session.model = new MobModel(type,
                    model.scale(), model.glow(), model.invisible(), model.equipment(), model.modelEngineId(),
                    model.skins()));
        } else if (slot == SCALE_SLOT) {
            replace(Math.max(0.1, ChatFormats.step(model.scale(), delta(event.getClick(), 0.1, 1))), model.glow(),
                    model.invisible(), model.equipment(), model.modelEngineId());
        } else if (slot == GLOW_SLOT) {
            replace(model.scale(), !model.glow(), model.invisible(), model.equipment(), model.modelEngineId());
        } else if (slot == INVISIBLE_SLOT) {
            replace(model.scale(), model.glow(), !model.invisible(), model.equipment(), model.modelEngineId());
        } else if (slot == MODEL_ENGINE_SLOT) {
            askOrClear(event, "gui.model.prompt_modelengine", ChatFormats.orNull(ChatFormats::text), id ->
                    replace(model.scale(), model.glow(), model.invisible(), model.equipment(), id));
        } else if (slot == SKINS_SLOT) {
            new MobSkinsEditorGUI(player, session, () -> new ModelEditorGUI(player, session, onBack).open()).open();
        } else if (slot >= EQUIPMENT_START_SLOT && slot < EQUIPMENT_START_SLOT + EQUIPMENT_SLOTS.length) {
            clickEquipment(event, EQUIPMENT_SLOTS[slot - EQUIPMENT_START_SLOT]);
        }
    }

    private void clickEquipment(InventoryClickEvent event, String key) {
        askOrClear(event, "gui.model.prompt_equipment",
                ChatFormats.orNull(ChatFormats.itemReference(id -> ItemsIntegration.resolveItemStack(id) != null)),
                reference -> {
                    MobModel model = session.model;
                    Map<String, String> equipment = new LinkedHashMap<>(model.equipment());
                    if (reference == null) {
                        equipment.remove(key);
                    } else {
                        equipment.put(key, reference);
                    }
                    replace(model.scale(), model.glow(), model.invisible(), equipment, model.modelEngineId());
                });
    }

    private void replace(double scale, boolean glow, boolean invisible, Map<String, String> equipment,
            String modelEngineId) {
        session.model = new MobModel(session.model.baseEntityType(), scale, glow, invisible, equipment, modelEngineId,
                session.model.skins());
        build();
    }

}
