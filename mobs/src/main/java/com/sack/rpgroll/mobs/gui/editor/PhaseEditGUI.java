package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.Strip;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Edita una {@link MobPhase} puntual. Las skills de la fase son skills ya
 * definidas en {@code session.skills} — una fase no crea skills nuevas,
 * las suma a las que el mob ya tiene (filosofía "aditiva" de fases).
 */
public class PhaseEditGUI extends EditorMenu {

    static final String BACKGROUND = "fase";
    static final int SIZE = 45;

    static final int ID_SLOT = 9;
    static final int THRESHOLD_SLOT = 10;
    static final int BOSSBAR_COLOR_SLOT = 11;
    static final int BOSSBAR_TITLE_SLOT = 12;
    static final int DIALOGUE_SLOT = 13;
    static final int PARTICLE_SLOT = 14;

    static final int ADD_MULTIPLIER_SLOT = 26;
    static final int ADD_SKILL_SLOT = 35;

    static final int BACK_SLOT = 44;

    private final MobEditorSession session;
    private final int index;
    private final Strip multipliers = new Strip(18, 8);
    private final Strip skills = new Strip(27, 8);

    public PhaseEditGUI(Player player, MobEditorSession session, int index, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.phase_edit.title", "id",
                session.phases.get(index).id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
        this.index = index;
    }

    private MobPhase phase() {
        return session.phases.get(index);
    }

    private void replace(MobPhase updated) {
        List<MobPhase> list = new ArrayList<>(session.phases);
        list.set(index, updated);
        session.phases = list;
        build();
    }

    private List<String> stats() {
        return phase().statMultipliers().keySet().stream().sorted().toList();
    }

    @Override
    void draw() {

        MobPhase phase = phase();

        button(ID_SLOT, Material.PAPER, lang.component("gui.common.id_label", "id", phase.id()),
                lang.component("gui.common.click_new_value"));

        button(THRESHOLD_SLOT, Material.NETHER_STAR, lang.component("gui.phase_edit.threshold_label", "value",
                number(phase.healthThresholdPercent())), lang.component("gui.common.click_plus5_25"),
                lang.component("gui.common.click_minus5_25"));

        optional(BOSSBAR_COLOR_SLOT, Material.DRAGON_HEAD, "bossbar_color", phase.bossBarColor(),
                "gui.phase_edit.no_change");
        optional(BOSSBAR_TITLE_SLOT, Material.NAME_TAG, "bossbar_title", phase.bossBarTitle(),
                "gui.phase_edit.no_change");
        optional(DIALOGUE_SLOT, Material.WRITABLE_BOOK, "dialogue", phase.dialogueLine(), "gui.common.none_label");
        optional(PARTICLE_SLOT, Material.BLAZE_POWDER, "particle", phase.particleEffect(),
                "gui.phase_edit.none_feminine");

        List<String> stats = stats();
        drawStrip(multipliers, stats.size(), i -> item(Material.REDSTONE,
                lang.component("gui.phase_edit.multiplier_label", "stat", stats.get(i), "value",
                        number(phase.statMultipliers().get(stats.get(i)))),
                lang.component("gui.common.shift_remove_dark")));

        button(ADD_MULTIPLIER_SLOT, Material.EMERALD, lang.component("gui.phase_edit.add_multiplier"),
                lang.component("gui.phase_edit.add_multiplier_hint"));

        drawStrip(skills, phase.skills().size(), i -> item(Material.BLAZE_ROD,
                Component.text(phase.skills().get(i).id(), NamedTextColor.YELLOW),
                lang.component("gui.common.shift_remove_dark")));

        button(ADD_SKILL_SLOT, Material.EMERALD, lang.component("gui.phase_edit.add_skill"),
                lang.component("gui.phase_edit.add_skill_hint"));
    }

    private void optional(int slot, Material material, String label, String value, String none) {
        button(slot, material, lang.component("gui.phase_edit." + label + "_label", "value",
                value != null ? value : lang.raw(none)), lang.component("gui.common.click_write_shift_remove"));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        MobPhase phase = phase();

        if (slot == ID_SLOT) {
            ask("gui.common.prompt_new_id_generic", ChatFormats::id, id -> session.renamePhase(index, id));
        } else if (slot == THRESHOLD_SLOT) {
            replace(withThreshold(phase, Math.clamp(ChatFormats.step(phase.healthThresholdPercent(),
                    delta(event.getClick(), 5, 25)), 0, 100)));
        } else if (slot == BOSSBAR_COLOR_SLOT) {
            askOrClear(event, "gui.phase_edit.prompt_bossbar_color",
                    ChatFormats.orNull(ChatFormats.nameOf(BossBar.Color.class)),
                    color -> replace(withBossBarColor(phase, color)));
        } else if (slot == BOSSBAR_TITLE_SLOT) {
            askOrClear(event, "gui.bossbar.prompt_title", ChatFormats.orNull(ChatFormats::text),
                    title -> replace(withBossBarTitle(phase, title)));
        } else if (slot == DIALOGUE_SLOT) {
            askOrClear(event, "gui.phase_edit.prompt_dialogue", ChatFormats.orNull(ChatFormats::text),
                    line -> replace(withDialogue(phase, line)));
        } else if (slot == PARTICLE_SLOT) {
            askOrClear(event, "gui.phase_edit.prompt_particle", ChatFormats.orNull(ChatFormats::particle),
                    particle -> replace(withParticle(phase, particle)));
        } else if (slot == ADD_MULTIPLIER_SLOT) {
            ask("gui.phase_edit.prompt_add_multiplier", ChatFormats::amount, stat -> {
                Map<String, Double> updated = new LinkedHashMap<>(phase.statMultipliers());
                updated.put(stat.getKey(), stat.getValue());
                replace(withMultipliers(phase, updated));
            });
        } else if (slot == ADD_SKILL_SLOT) {
            ask("gui.phase_edit.prompt_add_skill", this::skill, skill -> {
                List<MobSkill> updated = new ArrayList<>(phase.skills());
                updated.add(skill);
                replace(withSkills(phase, updated));
            });
        } else {
            List<String> stats = stats();
            if (!clickStrip(event, multipliers, stats.size(), i -> {
                Map<String, Double> updated = new LinkedHashMap<>(phase.statMultipliers());
                updated.remove(stats.get(i));
                replace(withMultipliers(phase, updated));
            })) {
                clickStrip(event, skills, phase.skills().size(), i -> {
                    List<MobSkill> updated = new ArrayList<>(phase.skills());
                    updated.remove(i);
                    replace(withSkills(phase, updated));
                });
            }
        }
    }

    private MobSkill skill(String line) {
        return session.skills.stream().filter(skill -> skill.id().equalsIgnoreCase(line.trim())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(line));
    }

    public static MobPhase withId(MobPhase phase, String id) {
        return new MobPhase(id, phase.healthThresholdPercent(), phase.statMultipliers(), phase.skills(),
                phase.bossBarColor(), phase.bossBarTitle(), phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withThreshold(MobPhase phase, double threshold) {
        return new MobPhase(phase.id(), threshold, phase.statMultipliers(), phase.skills(), phase.bossBarColor(),
                phase.bossBarTitle(), phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withMultipliers(MobPhase phase, Map<String, Double> multipliers) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), multipliers, phase.skills(),
                phase.bossBarColor(), phase.bossBarTitle(), phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withSkills(MobPhase phase, List<MobSkill> skills) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), phase.statMultipliers(), skills,
                phase.bossBarColor(), phase.bossBarTitle(), phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withBossBarColor(MobPhase phase, String color) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), phase.statMultipliers(), phase.skills(),
                color, phase.bossBarTitle(), phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withBossBarTitle(MobPhase phase, String title) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), phase.statMultipliers(), phase.skills(),
                phase.bossBarColor(), title, phase.dialogueLine(), phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withDialogue(MobPhase phase, String dialogue) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), phase.statMultipliers(), phase.skills(),
                phase.bossBarColor(), phase.bossBarTitle(), dialogue, phase.particleEffect()).withAttacksOf(phase);
    }

    public static MobPhase withParticle(MobPhase phase, String particle) {
        return new MobPhase(phase.id(), phase.healthThresholdPercent(), phase.statMultipliers(), phase.skills(),
                phase.bossBarColor(), phase.bossBarTitle(), phase.dialogueLine(), particle).withAttacksOf(phase);
    }

}
