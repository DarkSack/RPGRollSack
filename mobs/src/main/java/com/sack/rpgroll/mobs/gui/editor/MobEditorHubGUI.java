package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.mobs.gui.MobMenus;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.Locale;

/**
 * Punto de entrada del editor gráfico de un mob: un botón por componente
 * (Identidad, Modelo, Stats, Resistencias/Debilidades, IA, Skills,
 * Triggers, Fases, Loot, BossBar, Diálogos, Reglas de spawn, Datos
 * custom). Todos comparten la misma {@link MobEditorSession} — los
 * cambios se acumulan hasta presionar Guardar.
 */
public class MobEditorHubGUI extends InventoryGUI {

    static final String BACKGROUND = "criatura";
    static final int SIZE = 54;

    static final int PREVIEW_SLOT = 4;
    static final int IDENTITY_SLOT = 10;
    static final int MODEL_SLOT = 11;
    static final int STATS_SLOT = 12;
    static final int RESIST_SLOT = 13;
    static final int AI_SLOT = 14;
    static final int SKILLS_SLOT = 15;
    static final int TRIGGERS_SLOT = 16;
    static final int PHASES_SLOT = 19;
    static final int LOOT_SLOT = 20;
    static final int BOSSBAR_SLOT = 21;
    static final int DIALOGUES_SLOT = 22;
    static final int SPAWN_RULES_SLOT = 23;
    static final int CUSTOM_DATA_SLOT = 24;

    static final int SAVE_SLOT = 48;
    static final int CANCEL_SLOT = 50;

    private final MobEditorSession session;
    private final LangManager lang;

    public MobEditorHubGUI(Player player, MobEditorSession session) {
        super(player, MobMenus.title(BACKGROUND, session.chatPromptManager.lang().component("gui.editor.hub_title",
                "id", session.original.id())), SIZE);
        this.session = session;
        this.lang = session.chatPromptManager.lang();
    }

    @Override
    public void build() {

        clear();
        fill(MobMenus.filler());

        setItem(PREVIEW_SLOT, previewIcon());

        category(IDENTITY_SLOT, Material.NAME_TAG, "identity");
        category(MODEL_SLOT, Material.ARMOR_STAND, "model");
        category(STATS_SLOT, Material.REDSTONE, "stats");
        category(RESIST_SLOT, Material.SHIELD, "resist");
        category(AI_SLOT, Material.COMPASS, "ai");
        category(SKILLS_SLOT, Material.BLAZE_POWDER, "skills");
        category(TRIGGERS_SLOT, Material.COMPARATOR, "triggers");
        category(PHASES_SLOT, Material.NETHER_STAR, "phases");
        category(LOOT_SLOT, Material.CHEST, "loot");
        category(BOSSBAR_SLOT, Material.DRAGON_HEAD, "bossbar");
        category(DIALOGUES_SLOT, Material.WRITABLE_BOOK, "dialogues");
        category(SPAWN_RULES_SLOT, Material.GRASS_BLOCK, "spawn_rules");
        category(CUSTOM_DATA_SLOT, Material.NAME_TAG, "custom_data");

        setItem(SAVE_SLOT, MobMenus.button(ItemBuilder.createConfirmButton(lang.raw("gui.common.save_button"))));
        setItem(CANCEL_SLOT, MobMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.cancel_button"))));
    }

    private ItemStack previewIcon() {

        Material egg = Material.getMaterial(session.model.baseEntityType().toUpperCase(Locale.ROOT) + "_SPAWN_EGG");

        return EditorMenu.item(egg == null ? Material.ZOMBIE_HEAD : egg,
                ComponentUtils.parse(session.displayName).colorIfAbsent(NamedTextColor.WHITE),
                Component.text(session.original.id(), NamedTextColor.DARK_GRAY),
                lang.component("gui.browser.item_category_level", "category", session.category, "level",
                        session.level));
    }

    private void category(int slot, Material material, String name) {
        setItem(slot, MobMenus.button(EditorMenu.item(material, lang.component("gui.editor." + name + "_name"),
                lang.component("gui.editor." + name + "_desc"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        switch (event.getSlot()) {
            case IDENTITY_SLOT -> new IdentityEditorGUI(player, session, this::reopen).open();
            case MODEL_SLOT -> new ModelEditorGUI(player, session, this::reopen).open();
            case STATS_SLOT -> new MobStatsEditorGUI(player, session, this::reopen).open();
            case RESIST_SLOT -> new ResistancesEditorGUI(player, session, this::reopen).open();
            case AI_SLOT -> new AIEditorGUI(player, session, this::reopen).open();
            case SKILLS_SLOT -> new SkillsEditorGUI(player, session, this::reopen).open();
            case TRIGGERS_SLOT -> new MobTriggersEditorGUI(player, session, this::reopen).open();
            case PHASES_SLOT -> new PhasesEditorGUI(player, session, this::reopen).open();
            case LOOT_SLOT -> new LootEditorGUI(player, session, this::reopen).open();
            case BOSSBAR_SLOT -> new BossBarEditorGUI(player, session, this::reopen).open();
            case DIALOGUES_SLOT -> new DialoguesEditorGUI(player, session, this::reopen).open();
            case SPAWN_RULES_SLOT -> new SpawnRulesEditorGUI(player, session, this::reopen).open();
            case CUSTOM_DATA_SLOT -> new MobCustomDataEditorGUI(player, session, this::reopen).open();
            case SAVE_SLOT -> save();
            case CANCEL_SLOT -> close();
            default -> {
            }
        }
    }

    private void reopen() {
        new MobEditorHubGUI(player, session).open();
    }

    private void save() {

        try {
            session.save();
        } catch (IOException e) {
            // El menú sigue abierto: cerrarlo perdía lo editado.
            lang.send(player, "gui.editor.save_error", "error", e.getMessage());
            return;
        }

        lang.send(player, "gui.editor.save_success");
        close();
    }

}
