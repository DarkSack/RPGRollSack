package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobSkin;
import com.sack.rpgroll.mobs.gui.ChatFormats;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Editor de la lista de skins sorteables de un mob (peso + material +
 * custom-model-data cada una) — calcado de
 * {@code items/gui/editor/SkinsEditorGUI.java}, con la salvedad de que acá
 * el custom-model-data sí se pide por chat (es central para el reskin).
 */
public class MobSkinsEditorGUI extends ListMenu {

    static final String BACKGROUND = "aspectos";

    private final MobEditorSession session;

    public MobSkinsEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.model.skins.title", "id",
                session.original.id()), session.chatPromptManager, onBack, "gui.model.skins.add",
                "gui.model.skins.prompt_add");
        this.session = session;
    }

    @Override
    int count() {
        return session.model.skins().size();
    }

    @Override
    ItemStack icon(int index) {
        MobSkin skin = session.model.skins().get(index);
        String name = skin.reskin().material();
        Material material = name == null ? null : Material.getMaterial(name.toUpperCase(Locale.ROOT));
        return item(material == null || !material.isItem() ? Material.ARMOR_STAND : material,
                Component.text(skin.id(), NamedTextColor.AQUA),
                lang.component("gui.model.skins.entry_cmd", "value", skin.reskin().customModelData()),
                lang.component("gui.model.skins.entry_weight", "value", number(skin.weight())),
                lang.component("gui.common.shift_remove_hint"));
    }

    @Override
    void clickEntry(InventoryClickEvent event, int index) {
        if (event.isShiftClick()) {
            change(skins -> skins.remove(index));
            build();
        }
    }

    @Override
    void add() {
        ask("gui.model.skins.prompt_add", line -> ChatFormats.skin(line, Material::isItem), skin ->
                change(skins -> skins.add(skin)));
    }

    private void change(Consumer<List<MobSkin>> change) {
        MobModel model = session.model;
        List<MobSkin> skins = new ArrayList<>(model.skins());
        change.accept(skins);
        session.model = new MobModel(model.baseEntityType(), model.scale(), model.glow(), model.invisible(),
                model.equipment(), model.modelEngineId(), skins);
    }

}
